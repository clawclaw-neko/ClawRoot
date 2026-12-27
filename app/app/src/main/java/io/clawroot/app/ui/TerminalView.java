package io.clawroot.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import io.clawroot.app.term.TerminalEmulator;

/** Renders a {@link TerminalEmulator} grid and maps touch gestures to scrolling / the keyboard. */
public final class TerminalView extends View {

    public interface InputSink {
        void onCommit(String text);

        void onDelete(int count);

        void onKey(android.view.KeyEvent event);
    }

    public interface InputListener {
        void onResize(int cols, int rows);

        void onScrollToBottom();

        void onCopyRequested();

        void onKeyboardRequested();
    }

    private static final int[] ANSI = {
            0xFF1E2433, 0xFFF87171, 0xFF34D399, 0xFFFBBF24,
            0xFF60A5FA, 0xFFC084FC, 0xFF22D3EE, 0xFFE5E7EB,
            0xFF64748B, 0xFFFCA5A5, 0xFF86EFAC, 0xFFFDE68A,
            0xFF93C5FD, 0xFFD8B4FE, 0xFF67E8F9, 0xFFFFFFFF,
    };

    private static final int BG = 0xFF050810;
    private static final int FG = 0xFFE2E8F5;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TerminalEmulator emulator;
    private InputListener listener;
    private InputSink inputSink;
    private int cellWidth;
    private int cellHeight;
    private int leftPad;
    private int topPad;
    private int baselineOffset;
    private boolean blink = true;
    private float downY;
    private int scrollStart;
    private boolean dragging;
    private boolean moved;
    private long downTime;
    private boolean longPressFired;
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (!moved) {
                longPressFired = true;
                if (listener != null) {
                    listener.onCopyRequested();
                }
            }
        }
    };

    private final Runnable blinker = new Runnable() {
        @Override
        public void run() {
            blink = !blink;
            if (emulator != null && emulator.isCursorVisible()) {
                invalidate();
            }
            handler.postDelayed(this, 560);
        }
    };

    public TerminalView(Context ctx) {
        super(ctx);
        setBackgroundColor(BG);
        setFocusable(true);
        setFocusableInTouchMode(true);
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setTextSize(Ui.sp(ctx, 13));
        paint.setColor(FG);
        blockPaint.setColor(0xFF5B8CFF);
        blockPaint.setAlpha(150);
        handler.postDelayed(blinker, 560);
    }

    // The blink runnable re-posts itself forever. Without cancelling it here the
    // whole view hierarchy of every closed TerminalActivity stayed reachable and
    // the device kept waking twice a second.
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.removeCallbacks(blinker);
        handler.postDelayed(blinker, 560);
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(blinker);
        handler.removeCallbacks(longPress);
        super.onDetachedFromWindow();
    }

    public void setInputListener(InputListener listener) {
        this.listener = listener;
    }

    public void setInputSink(InputSink sink) {
        this.inputSink = sink;
    }

    @Override
    public boolean onCheckIsTextEditor() {
        return inputSink != null;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        if (inputSink == null) {
            return null;
        }
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION
                | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN;
        return new BaseInputConnection(this, false) {
            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                if (text != null && text.length() > 0) {
                    inputSink.onCommit(text.toString());
                }
                return true;
            }

            @Override
            public boolean setComposingText(CharSequence text, int newCursorPosition) {
                return true;
            }

            @Override
            public boolean finishComposingText() {
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                inputSink.onDelete(beforeLength + afterLength);
                return true;
            }

            @Override
            public boolean performEditorAction(int actionCode) {
                inputSink.onCommit("\r");
                return true;
            }

            @Override
            public boolean sendKeyEvent(android.view.KeyEvent event) {
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    inputSink.onKey(event);
                }
                return true;
            }
        };
    }

    public void setEmulator(TerminalEmulator emulator) {
        this.emulator = emulator;
        requestLayout();
        invalidate();
    }

    public TerminalEmulator emulator() {
        return emulator;
    }

    private void metrics() {
        if (cellWidth > 0) {
            return;
        }
        cellWidth = (int) Math.ceil(paint.measureText("M"));
        if (cellWidth <= 0) {
            cellWidth = 8;
        }
        Paint.FontMetrics fm = paint.getFontMetrics();
        cellHeight = (int) Math.ceil(fm.descent - fm.ascent + 2);
        baselineOffset = (int) Math.ceil(-fm.ascent + 1);
        leftPad = Ui.dp(getContext(), 4);
        topPad = Ui.dp(getContext(), 4);
    }

    public int columnsFor(int width) {
        metrics();
        return Math.max(2, (width - leftPad * 2) / cellWidth);
    }

    public int rowsFor(int height) {
        metrics();
        return Math.max(2, (height - topPad * 2) / cellHeight);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (emulator == null || listener == null) {
            return;
        }
        int cols = columnsFor(w);
        int rows = rowsFor(h);
        if (cols != emulator.getCols() || rows != emulator.getRows()) {
            emulator.resize(cols, rows);
            listener.onResize(cols, rows);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (emulator == null) {
            return;
        }
        metrics();
        int rows = emulator.getRows();
        int cols = emulator.getCols();

        for (int row = 0; row < rows; row++) {
            TerminalEmulator.Line line = emulator.displayLine(row);
            int y = topPad + row * cellHeight;
            int lineCols = Math.min(cols, line.text.length);

            // background colours
            for (int col = 0; col < lineCols; col++) {
                int bg = effectiveBg(line, col);
                if (bg != TerminalEmulator.DEFAULT_BG) {
                    rect.set(leftPad + col * cellWidth, y,
                            leftPad + (col + 1) * cellWidth, y + cellHeight);
                    paint.setColor(bg);
                    canvas.drawRect(rect, paint);
                }
            }

            // glyphs, grouped into runs of identical style
            int col = 0;
            while (col < lineCols) {
                char ch = line.text[col];
                if (ch == '\0' || line.width[col] == 2) {
                    col++;
                    continue;
                }
                int style = line.attr[col] & 0xFF;
                int fg = effectiveFg(line, col);
                int start = col;
                StringBuilder run = new StringBuilder();
                while (col < lineCols) {
                    char c = line.text[col];
                    if (c == '\0' || line.width[col] == 2) {
                        break;
                    }
                    if ((line.attr[col] & 0xFF) != style) {
                        break;
                    }
                    if (effectiveFg(line, col) != fg) {
                        break;
                    }
                    boolean wide = line.width[col] == 1;
                    run.append(c);
                    col++;
                    if (wide) {
                        break;
                    }
                }
                paint.setColor(fg);
                paint.setFakeBoldText((style & TerminalEmulator.ATTR_BOLD) != 0);
                paint.setUnderlineText(false);
                float x = leftPad + start * cellWidth;
                float baseline = y + baselineOffset;
                canvas.drawText(run.toString(), x, baseline, paint);
                if ((style & TerminalEmulator.ATTR_UNDERLINE) != 0) {
                    paint.setStrokeWidth(Math.max(1, Ui.dp(getContext(), 1)));
                    canvas.drawLine(x, baseline + 1, x + run.length() * cellWidth, baseline + 1, paint);
                }
                if ((style & TerminalEmulator.ATTR_STRIKE) != 0) {
                    canvas.drawLine(x, baseline - cellHeight * 0.3f,
                            x + run.length() * cellWidth, baseline - cellHeight * 0.3f, paint);
                }
            }

            // cursor
            if (emulator.getScrollOffset() == 0 && emulator.isCursorVisible()
                    && row == emulator.getCursorY() && blink
                    && emulator.getCursorX() < lineCols) {
                blockPaint.setColor(0xFF5B8CFF);
                blockPaint.setAlpha(150);
                int cx = emulator.getCursorX();
                rect.set(leftPad + cx * cellWidth, y,
                        leftPad + (cx + 1) * cellWidth, y + cellHeight);
                canvas.drawRect(rect, blockPaint);
                char under = line.text[cx];
                if (under != '\0' && line.width[cx] != 2) {
                    paint.setColor(0xFF06101F);
                    paint.setFakeBoldText(false);
                    canvas.drawText(String.valueOf(under), leftPad + cx * cellWidth,
                            y + baselineOffset, paint);
                }
            }
        }

        int scrollback = emulator.getScrollbackSize();
        if (scrollback > 0) {
            int total = scrollback + rows;
            int visibleStart = total - rows - emulator.getScrollOffset();
            float top = topPad + (visibleStart / (float) total) * (rows * cellHeight);
            float height = (rows / (float) total) * (rows * cellHeight);
            blockPaint.setColor(0x66FFFFFF);
            blockPaint.setAlpha(90);
            canvas.drawRect(getWidth() - Ui.dp(getContext(), 3), top,
                    getWidth(), top + Math.max(height, Ui.dp(getContext(), 12)), blockPaint);
            blockPaint.setColor(0xFF5B8CFF);
            blockPaint.setAlpha(150);
        }
    }

    private int effectiveBg(TerminalEmulator.Line line, int col) {
        int bg = line.bg[col];
        boolean inverse = (line.attr[col] & TerminalEmulator.ATTR_INVERSE) != 0;
        int fg = line.fg[col];
        if (inverse) {
            return resolve(fg, FG);
        }
        return resolve(bg, BG);
    }

    private int effectiveFg(TerminalEmulator.Line line, int col) {
        int fg = line.fg[col];
        int bg = line.bg[col];
        boolean inverse = (line.attr[col] & TerminalEmulator.ATTR_INVERSE) != 0;
        if (inverse) {
            return resolve(bg, BG);
        }
        int color = resolve(fg, FG);
        if ((line.attr[col] & TerminalEmulator.ATTR_BOLD) != 0 && fg >= 0 && fg < 8) {
            color = ANSI[fg + 8];
        }
        if ((line.attr[col] & TerminalEmulator.ATTR_DIM) != 0) {
            color = (color & 0xFF000000) | (((color >> 16) & 0xFF) / 2 << 16)
                    | (((color >> 8) & 0xFF) / 2 << 8) | ((color & 0xFF) / 2);
        }
        return color;
    }

    private static int resolve(int color, int fallback) {
        if (color == TerminalEmulator.DEFAULT_FG || color == TerminalEmulator.DEFAULT_BG) {
            return fallback;
        }
        if (color < 0) {
            return fallback;
        }
        if ((color & 0x1000000) != 0) {
            return 0xFF000000 | (color & 0xFFFFFF);
        }
        if (color < 16) {
            return ANSI[color];
        }
        int index = color - 16;
        if (index < 216) {
            int r = index / 36;
            int g = (index / 6) % 6;
            int b = index % 6;
            return 0xFF000000 | (cube(r) << 16) | (cube(g) << 8) | cube(b);
        }
        int gray = 8 + (index - 216) * 10;
        gray = Math.min(255, gray);
        return 0xFF000000 | (gray << 16) | (gray << 8) | gray;
    }

    private static int cube(int value) {
        return value == 0 ? 0 : 55 + value * 40;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (emulator == null) {
            return true;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = event.getY();
                downTime = System.currentTimeMillis();
                scrollStart = emulator.getScrollOffset();
                dragging = false;
                moved = false;
                longPressFired = false;
                handler.postDelayed(longPress, 520);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dy = event.getY() - downY;
                if (Math.abs(dy) > cellHeight) {
                    dragging = true;
                    moved = true;
                    handler.removeCallbacks(longPress);
                    int delta = (int) (dy / cellHeight);
                    emulator.setScrollOffset(scrollStart + delta);
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPress);
                if (longPressFired) {
                    return true;
                }
                if (!moved && System.currentTimeMillis() - downTime < 400) {
                    if (listener != null) {
                        listener.onKeyboardRequested();
                    }
                } else if (emulator.getScrollOffset() > 0 && listener != null) {
                    listener.onScrollToBottom();
                }
                dragging = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performLongClick() {
        if (listener != null) {
            listener.onCopyRequested();
            return true;
        }
        return super.performLongClick();
    }

    public void onScrollUp() {
        if (emulator != null) {
            emulator.scrollLines(Math.max(1, emulator.getRows() / 2));
            invalidate();
        }
    }

    public void onScrollDown() {
        if (emulator != null) {
            emulator.scrollLines(-Math.max(1, emulator.getRows() / 2));
            invalidate();
        }
    }

    public void scrollToBottom() {
        if (emulator != null) {
            emulator.scrollToBottom();
            invalidate();
        }
    }

    public void onData() {
        if (emulator != null) {
            emulator.scrollToBottom();
            invalidate();
        }
    }
}
