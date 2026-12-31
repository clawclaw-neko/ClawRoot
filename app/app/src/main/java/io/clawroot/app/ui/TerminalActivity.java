package io.clawroot.app.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.clawroot.app.App;
import io.clawroot.app.Api;
import io.clawroot.app.Bootstrap;
import io.clawroot.app.ContainerTools;
import io.clawroot.app.TerminalLog;
import io.clawroot.app.term.TerminalEmulator;
import io.clawroot.app.term.TerminalSession;

/**
 * Rewritten terminal screen: direct IME typing into the terminal view (no hidden proxy and no
 * send-button composer), plus a session controller that logs every frame, keeps the session
 * alive with resizes and reconnects on its own.
 */
public class TerminalActivity extends Activity implements TerminalView.InputListener, TerminalView.InputSink {

    public static final String EXTRA_NAME = "name";
    public static final String VM_NAME = "__clawroot_vm__";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<TextView> keyChips = new ArrayList<TextView>();

    private String container;
    private boolean isVm;
    private TerminalView terminalView;
    private TerminalEmulator emulator;
    private TerminalSession session;
    private TextView statusView;
    private TextView trafficView;
    private LinearLayout errorBox;
    private View terminalShell;

    private boolean ctrlOn;
    private boolean destroyed;
    private boolean firstOutput;
    private long lastTrafficUpdate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyTheme(this);
        Ui.applyStatusBar(this);
        container = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_NAME);
        if (container == null) {
            container = "";
        }
        isVm = VM_NAME.equals(container);
        buildUi();
        TerminalLog.log(this, "screen open " + container);
        readyAndConnect();
    }

    private void buildUi() {
        Window window = getWindow();
        window.setStatusBarColor(Ui.BG);
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);

        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        TextView back = Ui.icon(this, "‹", Ui.INK);
        back.setTextSize(26);
        back.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 10), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(back);

        android.widget.ImageView distroIcon = new android.widget.ImageView(this);
        String distroId = container;
        org.json.JSONObject info = io.clawroot.app.App.get().findContainer(container);
        if (info != null) distroId = info.optString("distro", container);
        int drawable = ContainersPane.distroDrawable(distroId);
        if (drawable != 0) {
            distroIcon.setImageResource(drawable);
            distroIcon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    Ui.dp(this, 30), Ui.dp(this, 30));
            iconParams.rightMargin = Ui.dp(this, 8);
            header.addView(distroIcon, iconParams);
        }
        LinearLayout titles = Ui.column(this);
        TextView title = Ui.text(this, isVm ? "Docker VM" : container, 15, Ui.INK, true);
        statusView = Ui.text(this, "准备中…", 11, Ui.WARN, false);
        titles.addView(title);
        titles.addView(statusView);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        trafficView = Ui.text(this, "", 10, Ui.MUTED, false);
        header.addView(trafficView);

        TextView toolbox = Ui.icon(this, "🧰", Ui.MUTED);
        toolbox.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        toolbox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ToolsSheet.open(TerminalActivity.this, container);
            }
        });
        if (!isVm) {
            header.addView(toolbox);
        }

        TextView keyboard = Ui.icon(this, "⌨", Ui.MUTED);
        keyboard.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        keyboard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                focusInput();
            }
        });
        header.addView(keyboard);

        TextView compose = Ui.icon(this, "✎", Ui.MUTED);
        compose.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        compose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openInputDialog();
            }
        });
        header.addView(compose);

        TextView reconnect = Ui.icon(this, "↻", Ui.MUTED);
        reconnect.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        reconnect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restartSession();
            }
        });
        header.addView(reconnect);
        root.addView(header);

        terminalShell = new LinearLayout(this);
        ((LinearLayout) terminalShell).setOrientation(LinearLayout.VERTICAL);
        ((LinearLayout) terminalShell).setBackgroundColor(0xFF050810);
        root.addView(terminalShell, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        terminalView = new TerminalView(this);
        terminalView.setInputListener(this);
        terminalView.setInputSink(this);
        emulator = new TerminalEmulator(80, 24);
        emulator.setResponder(new TerminalEmulator.Responder() {
            @Override
            public void write(byte[] data) {
                sendRaw(data);
            }
        });
        terminalView.setEmulator(emulator);
        ((LinearLayout) terminalShell).addView(terminalView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        errorBox = Ui.column(this);
        errorBox.setVisibility(View.GONE);
        errorBox.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        ((LinearLayout) terminalShell).addView(errorBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView keys = new HorizontalScrollView(this);
        keys.setHorizontalScrollBarEnabled(false);
        LinearLayout keyBar = Ui.row(this);
        keyBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 8));
        keyBar.setBackgroundColor(Ui.BG_SOFT);
        addKey(keyBar, "Esc", "\u001b");
        addKey(keyBar, "Tab", "\t");
        addKey(keyBar, "Ctrl", null);
        addKey(keyBar, "^C", "\u0003");
        addKey(keyBar, "^D", "\u0004");
        addArrow(keyBar, "↑", 'A');
        addArrow(keyBar, "↓", 'B');
        addArrow(keyBar, "←", 'D');
        addArrow(keyBar, "→", 'C');
        addKey(keyBar, "⏎", "\r");
        addKey(keyBar, "键盘", null);
        addKey(keyBar, "粘贴", null);
        keys.addView(keyBar);
        root.addView(keys, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }

    private void addKey(LinearLayout bar, String label, final String data) {
        final TextView chip = Ui.chip(this, label, false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = Ui.dp(this, 6);
        bar.addView(chip, params);
        if ("Ctrl".equals(label)) {
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ctrlOn = !ctrlOn;
                    Ui.setChipActive(chip, ctrlOn);
                }
            });
        } else if ("键盘".equals(label)) {
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    focusInput();
                }
            });
        } else if ("粘贴".equals(label)) {
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pasteClipboard();
                }
            });
        } else {
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendRaw(data.getBytes());
                    focusInput();
                }
            });
        }
        keyChips.add(chip);
    }

    private void addArrow(LinearLayout bar, String label, final char code) {
        final TextView chip = Ui.chip(this, label, false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = Ui.dp(this, 6);
        bar.addView(chip, params);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendArrow(code);
            }
        });
        keyChips.add(chip);
    }

    private void sendArrow(char code) {
        String sequence = emulator != null && emulator.isApplicationCursorKeys()
                ? "\u001bO" + code : "\u001b[" + code;
        sendRaw(sequence.getBytes());
    }

    private void readyAndConnect() {
        if (isVm) {
            hideError();
            startSession();
            return;
        }
        setStatus("检查容器…", Ui.WARN);
        App.get().ready(container, new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (error != null) {
                    showError("检查容器失败: " + error);
                    return;
                }
                if (result != null && result.optBoolean("ok", false)) {
                    hideError();
                    prepareFilesystemThenConnect();
                } else {
                    showError(result == null ? "未知错误" : result.optString("error", "容器不可用"));
                }
            }
        });
    }

    private void prepareFilesystemThenConnect() {
        final JSONObject info = App.get().findContainer(container);
        if (info == null) {
            startSession();
            return;
        }
        if (ContainerTools.isSharedStorage(ContainerTools.rootfs(info))) {
            showError("容器根文件系统位于共享存储（/sdcard），该分区挂载为 noexec，proot 无法执行容器内的程序。请重新安装到应用私有目录。");
            return;
        }
        if (ContainerTools.executableOk(info)) {
            startSession();
            return;
        }
        setStatus("修复执行权限…", Ui.WARN);
        TerminalLog.log(this, "fix exec bits before connect");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String report = ContainerTools.fixExecPermissions(info);
                TerminalLog.log(TerminalActivity.this, "fix: " + report.replace('\n', ' '));
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!destroyed) {
                            setStatus("权限已修复，连接中…", Ui.GOOD);
                            startSession();
                        }
                    }
                });
            }
        }, "clawroot-perm").start();
    }

    private void startSession() {
        stopSession();
        firstOutput = false;
        emulator.reset();
        terminalView.invalidate();
        session = new TerminalSession(container, Bootstrap.port(this), Bootstrap.token(this),
                emulator.getCols(), emulator.getRows(), new TerminalSession.Listener() {
            @Override
            public void onState(final boolean connected, final String detail) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) {
                            return;
                        }
                        setStatus(detail, connected ? Ui.GOOD : Ui.WARN);
                        if (connected) {
                            focusInput();
                        }
                    }
                });
            }

            @Override
            public void onData(final byte[] data) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) {
                            return;
                        }
                        if (!firstOutput) {
                            firstOutput = true;
                            setStatus("已连接", Ui.GOOD);
                        }
                        emulator.feed(data);
                        terminalView.onData();
                        updateTraffic(false);
                    }
                });
            }

            @Override
            public void onLog(final String line) {
                TerminalLog.log(TerminalActivity.this, line);
            }
        });
        session.start();
        setStatus("连接中…", Ui.WARN);
    }

    private void stopSession() {
        if (session != null) {
            session.stop();
            session = null;
        }
    }

    private void restartSession() {
        TerminalLog.log(this, "manual restart");
        stopSession();
        startSession();
    }

    private void sendRaw(byte[] data) {
        if (session == null || data == null || data.length == 0) {
            return;
        }
        session.sendBytes(data);
        updateTraffic(true);
    }

    private void updateTraffic(boolean outgoing) {
        long now = System.currentTimeMillis();
        if (!outgoing && now - lastTrafficUpdate < 700) {
            return;
        }
        lastTrafficUpdate = now;
        if (trafficView != null && session != null) {
            trafficView.setText("↓" + session.bytesIn() + "B ↑" + session.bytesOut() + "B");
        }
    }

    @Override
    public void onCommit(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (ctrlOn) {
            StringBuilder mapped = new StringBuilder();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                        || c == ' ' || c == '[' || c == '\\' || c == ']' || c == '^' || c == '_') {
                    mapped.append((char) (Character.toUpperCase(c) & 0x1F));
                } else {
                    mapped.append(c);
                }
            }
            ctrlOn = false;
            for (TextView chip : keyChips) {
                if ("Ctrl".equals(chip.getText().toString())) {
                    Ui.setChipActive(chip, false);
                }
            }
            text = mapped.toString();
        }
        sessionSend(text);
    }

    @Override
    public void onDelete(int count) {
        if (count <= 0) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append('\u007f');
        }
        sessionSend(sb.toString());
    }

    @Override
    public void onKey(KeyEvent event) {
        handleHardwareKey(event);
    }

    private void sessionSend(String text) {
        TerminalLog.log(this, "input " + WsPreview.quote(text));
        if (session != null) {
            session.sendText(text);
            updateTraffic(true);
        }
    }

    private boolean handleHardwareKey(KeyEvent event) {
        int keyCode = event.getKeyCode();
        boolean ctrl = event.isCtrlPressed();
        if (ctrl && keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z) {
            sendRaw(new byte[]{(byte) (keyCode - KeyEvent.KEYCODE_A + 1)});
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_ENTER:
                sendRaw(new byte[]{'\r'});
                return true;
            case KeyEvent.KEYCODE_DEL:
                sendRaw(new byte[]{0x7F});
                return true;
            case KeyEvent.KEYCODE_TAB:
                sendRaw(new byte[]{'\t'});
                return true;
            case KeyEvent.KEYCODE_ESCAPE:
                sendRaw(new byte[]{0x1B});
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                sendArrow('A');
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                sendArrow('B');
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                sendArrow('C');
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                sendArrow('D');
                return true;
            default:
                if (!ctrl) {
                    int unicode = event.getUnicodeChar(event.getMetaState());
                    if (unicode > 0x1F && unicode != 0x7F) {
                        sendRaw(new String(Character.toChars(unicode)).getBytes());
                        return true;
                    }
                }
                return false;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && handleHardwareKey(event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void focusInput() {
        if (terminalView == null) {
            return;
        }
        terminalView.setFocusableInTouchMode(true);
        if (!terminalView.requestFocus()) {
            terminalView.requestFocusFromTouch();
        }
        final InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) {
            return;
        }
        terminalView.post(new Runnable() {
            @Override
            public void run() {
                boolean shown = imm.showSoftInput(terminalView, InputMethodManager.SHOW_IMPLICIT);
                TerminalLog.log(TerminalActivity.this, "ime show=" + shown
                        + " focus=" + terminalView.hasFocus() + " window=" + hasWindowFocus());
                if (!shown) {
                    imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0);
                }
            }
        });
    }

    private void pasteClipboard() {
        try {
            ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null || !manager.hasPrimaryClip()) {
                toast("剪贴板为空");
                return;
            }
            CharSequence text = manager.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (text == null || text.length() == 0) {
                toast("剪贴板为空");
                return;
            }
            sessionSend(text.toString());
        } catch (Exception e) {
            toast("粘贴失败: " + e.getMessage());
        }
    }

    private void openInputDialog() {
        Popup.prompt(this, "发送到终端（自动回车）", "输入命令或文本", false, new Popup.TextListener() {
            @Override
            public void onText(String value) {
                if (!value.isEmpty()) {
                    sessionSend(value + "\r");
                }
            }
        });
    }

    private void showError(String detail) {
        errorBox.removeAllViews();
        errorBox.setVisibility(View.VISIBLE);
        terminalView.setVisibility(View.GONE);
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "无法启动容器", 16, Ui.BAD, true));
        TextView message = Ui.text(this, detail, 12, Ui.MUTED, false);
        message.setTextIsSelectable(true);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = Ui.dp(this, 8);
        card.addView(message, messageParams);
        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 14), 0, 0);
        TextView repair = Ui.button(this, "修复容器并重试", true);
        repair.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                repairAndRetry();
            }
        });
        TextView close = Ui.button(this, "返回", false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionParams.rightMargin = Ui.dp(this, 8);
        actions.addView(repair, actionParams);
        actions.addView(close, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(actions);
        card.addView(Ui.text(this,
                "提示：容器必须位于应用私有目录，共享存储（/sdcard）为 noexec，proot 无法执行容器内的程序。",
                11, Ui.MUTED, false));
        errorBox.addView(card);
        setStatus("容器不可用", Ui.BAD);
    }

    private void hideError() {
        errorBox.setVisibility(View.GONE);
        terminalView.setVisibility(View.VISIBLE);
    }

    private void repairAndRetry() {
        setStatus("正在修复…", Ui.WARN);
        App.get().containerAction(container, "repair", new JSONObject(), new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (error != null) {
                    showError("修复失败: " + error);
                    return;
                }
                int restored = result == null ? 0 : result.optInt("restored");
                toast("已恢复 " + restored + " 个文件");
                readyAndConnect();
            }
        });
    }

    private void setStatus(String text, int color) {
        if (statusView != null) {
            statusView.setText(text);
            statusView.setTextColor(color);
        }
        TerminalLog.log(this, "status: " + text);
    }

    private void toast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onResize(int cols, int rows) {
        if (session != null) {
            session.resize(cols, rows);
        }
    }

    @Override
    public void onScrollToBottom() {
        terminalView.scrollToBottom();
    }

    @Override
    public void onCopyRequested() {
        Popup.list(this, "终端操作", new String[]{"复制屏幕内容", "粘贴到终端", "输入命令"},
                new Popup.IndexListener() {
                    @Override
                    public void onIndex(int which) {
                        if (which == 0) {
                            ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                            manager.setPrimaryClip(ClipData.newPlainText("clawroot-terminal", emulator.getScreenText()));
                            toast("已复制终端内容");
                        } else if (which == 1) {
                            pasteClipboard();
                        } else {
                            openInputDialog();
                        }
                    }
                });
    }

    @Override
    public void onKeyboardRequested() {
        focusInput();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        stopSession();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Small helper to keep input logging readable. */
    private static final class WsPreview {
        static String quote(String text) {
            if (text == null) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < text.length() && i < 60; i++) {
                char c = text.charAt(i);
                if (c == '\r') {
                    sb.append("\\r");
                } else if (c == '\n') {
                    sb.append("\\n");
                } else if (c == '\t') {
                    sb.append("\\t");
                } else if (c >= 32 && c < 127) {
                    sb.append(c);
                } else {
                    sb.append("\\x").append(String.format("%02x", (int) c));
                }
            }
            return sb.toString();
        }
    }
}
