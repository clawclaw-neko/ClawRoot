package io.clawroot.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Built-in maintenance and setup tools for a container.
 *
 * <p>Every tool is a shell script executed as root inside the container through
 * {@code clawroot exec}. Names and hostnames are validated and all interpolated values are
 * single-quote escaped, so a tool cannot be turned into arbitrary shell injection from the UI.</p>
 */
public final class Toolbox {

    public interface Builder {
        String build(String[] values);
    }

    public static final class Tool {
        public final String id;
        public final String title;
        public final String description;
        public final String warning;
        public final boolean heavy;
        public final String[] fields;
        public final boolean[] secret;
        public final String[] hints;
        public final Builder builder;
        public final boolean backup;

        Tool(String id, String title, String description, String warning, boolean heavy,
             String[] fields, boolean[] secret, String[] hints, Builder builder, boolean backup) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.warning = warning;
            this.heavy = heavy;
            this.fields = fields;
            this.secret = secret;
            this.hints = hints;
            this.builder = builder;
            this.backup = backup;
        }
    }

    private static final String DETECT =
            "if command -v apt-get >/dev/null 2>&1; then PM=apt; "
                    + "elif command -v apk >/dev/null 2>&1; then PM=apk; "
                    + "elif command -v pacman >/dev/null 2>&1; then PM=pacman; "
                    + "elif command -v dnf >/dev/null 2>&1; then PM=dnf; else PM=; fi\n";

    private Toolbox() {
    }

    public static List<Tool> tools() {
        List<Tool> list = new ArrayList<Tool>();

        list.add(new Tool("adduser", "新建 sudo 用户",
                "创建一个普通用户并授予 sudo 权限，密码使用你填写的值。",
                null, false,
                new String[]{"用户名", "密码"}, new boolean[]{false, true},
                new String[]{"例如 dev", "至少 6 位"},
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        String user = shQuote(v[0]);
                        String pass = shQuote(v[1]);
                        return "set -e\n"
                                + "U=" + user + "; P=" + pass + "\n"
                                + "case \"$U\" in ''|*[!A-Za-z0-9._-]*) echo '用户名非法'; exit 2;; esac\n"
                                + "if ! command -v sudo >/dev/null 2>&1; then\n"
                                + "  if command -v apt-get >/dev/null 2>&1; then apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y sudo;\n"
                                + "  elif command -v apk >/dev/null 2>&1; then apk add sudo; fi\n"
                                + "fi\n"
                                + "if command -v useradd >/dev/null 2>&1; then\n"
                                + "  id \"$U\" >/dev/null 2>&1 || useradd -m -s /bin/bash \"$U\"\n"
                                + "  echo \"$U:$P\" | chpasswd\n"
                                + "  if command -v sudo >/dev/null 2>&1; then\n"
                                + "    (usermod -aG sudo \"$U\" 2>/dev/null || usermod -aG wheel \"$U\" 2>/dev/null || true)\n"
                                + "  fi\n"
                                + "else\n"
                                + "  id \"$U\" >/dev/null 2>&1 || adduser -D -s /bin/sh \"$U\"\n"
                                + "  echo \"$U:$P\" | chpasswd\n"
                                + "  addgroup \"$U\" wheel 2>/dev/null || true\n"
                                + "fi\n"
                                + "mkdir -p /etc/sudoers.d\n"
                                + "echo \"$U ALL=(ALL) ALL\" > \"/etc/sudoers.d/clawroot-$U\"\n"
                                + "chmod 440 \"/etc/sudoers.d/clawroot-$U\" 2>/dev/null || true\n"
                                + "echo \"用户 $U 已创建，并写入 /etc/sudoers.d/clawroot-$U\"\n";
                    }
                }, false));

        list.add(new Tool("rename-root", "修改 root 用户名",
                "把容器内的 root 账号改名（家目录保持 /root），并同步修改引擎的默认登录用户。",
                "这是高风险操作：会改写 /etc/passwd、/etc/shadow、/etc/group。建议先备份容器；改名后若异常，可在容器内把 .clawroot.bak 文件恢复。",
                false,
                new String[]{"新用户名"}, new boolean[]{false},
                new String[]{"例如 admin"},
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        String name = shQuote(v[0]);
                        return "set -e\n"
                                + "N=" + name + "\n"
                                + "case \"$N\" in ''|*[!A-Za-z0-9._-]*) echo '用户名非法'; exit 2;; esac\n"
                                + "[ \"$N\" != root ] || { echo '名称与原来相同'; exit 0; }\n"
                                + "grep -q '^root:' /etc/passwd || { echo '未找到 root 账号'; exit 3; }\n"
                                + "cp -a /etc/passwd /etc/passwd.clawroot.bak 2>/dev/null || true\n"
                                + "[ -f /etc/shadow ] && cp -a /etc/shadow /etc/shadow.clawroot.bak 2>/dev/null || true\n"
                                + "sed -i \"s/^root:/$N:/\" /etc/passwd\n"
                                + "[ -f /etc/shadow ] && sed -i \"s/^root:/$N:/\" /etc/shadow\n"
                                + "[ -f /etc/group ] && sed -i \"s/^root:/$N:/\" /etc/group\n"
                                + "[ -f /etc/gshadow ] && sed -i \"s/^root:/$N:/\" /etc/gshadow\n"
                                + "for f in /etc/sudoers /etc/sudoers.d/*; do [ -f \"$f\" ] && sed -i \"s/^root\\([[:space:]]\\)/$N\\1/\" \"$f\" 2>/dev/null || true; done\n"
                                + "echo \"root 已改名为 $N，家目录保持 /root\"\n";
                    }
                }, false));

        list.add(new Tool("common-tools", "安装常用命令",
                "安装 vim、git、curl、wget、htop、tmux、unzip、zip、nano、python3。",
                null, true, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n" + DETECT
                                + "case \"$PM\" in\n"
                                + "  apt) apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y vim git curl wget htop tmux unzip zip nano python3 ;;\n"
                                + "  apk) apk update && apk add vim git curl wget htop tmux unzip zip nano python3 ;;\n"
                                + "  pacman) pacman -Sy --noconfirm vim git curl wget htop tmux unzip zip nano python ;;\n"
                                + "  dnf) dnf install -y vim git curl wget htop tmux unzip zip nano python3 ;;\n"
                                + "  *) echo '未识别包管理器'; exit 1 ;;\n"
                                + "esac\n"
                                + "echo '常用工具安装完成'\n";
                    }
                }, false));

        list.add(new Tool("mirrors", "配置国内镜像源",
                "把 apt / apk / pacman 的下载地址切换到清华 TUNA 镜像，安装软件明显更快。",
                null, false, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n"
                                + "changed=0\n"
                                + "if [ -d /etc/apt ]; then\n"
                                + "  for f in $(grep -rlE 'archive\\.ubuntu\\.com|security\\.ubuntu\\.com|deb\\.debian\\.org|security\\.debian\\.org' /etc/apt 2>/dev/null); do\n"
                                + "    sed -i 's|https\\?://archive\\.ubuntu\\.com|https://mirrors.tuna.tsinghua.edu.cn|g; s|https\\?://security\\.ubuntu\\.com|https://mirrors.tuna.tsinghua.edu.cn|g; s|https\\?://deb\\.debian\\.org|https://mirrors.tuna.tsinghua.edu.cn|g; s|https\\?://security\\.debian\\.org|https://mirrors.tuna.tsinghua.edu.cn|g' \"$f\"\n"
                                + "    changed=1\n"
                                + "  done\n"
                                + "fi\n"
                                + "if [ -f /etc/apk/repositories ]; then\n"
                                + "  sed -i 's|https\\?://[^/]*/alpine|https://mirrors.tuna.tsinghua.edu.cn/alpine|g' /etc/apk/repositories\n"
                                + "  changed=1\n"
                                + "fi\n"
                                + "if [ -f /etc/pacman.d/mirrorlist ]; then\n"
                                + "  sed -i 's|^Server = .*|Server = https://mirrors.tuna.tsinghua.edu.cn/archlinux/$repo/os/$arch|' /etc/pacman.d/mirrorlist\n"
                                + "  changed=1\n"
                                + "fi\n"
                                + "if [ \"$changed\" = 1 ]; then echo '已切换为清华 TUNA 镜像'; else echo '未找到可修改的镜像配置'; fi\n";
                    }
                }, false));

        list.add(new Tool("desktop-install", "安装可视化桌面（XFCE + VNC）",
                "安装 XFCE 桌面和 TigerVNC，完成后用 VNC 客户端连接 127.0.0.1:5901 查看桌面。密码 clawroot123。",
                "会下载约 400-800MB 的软件包，耗时可能较长，请保持应用在前台并确保网络稳定。",
                true, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n" + DETECT
                                + "case \"$PM\" in\n"
                                + "  apt) apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y xfce4 xfce4-terminal dbus-x11 tigervnc-standalone-server ;;\n"
                                + "  apk) apk update && apk add xfce4 xfce4-terminal dbus tigervnc ;;\n"
                                + "  pacman) pacman -Sy --noconfirm xfce4 xfce4-terminal tigervnc dbus ;;\n"
                                + "  dnf) dnf install -y @xfce-desktop-environment tigervnc-server dbus-x11 ;;\n"
                                + "  *) echo '未识别包管理器'; exit 1 ;;\n"
                                + "esac\n"
                                + "if ! command -v vncserver >/dev/null 2>&1 && [ \"$PM\" = apk ]; then apk add tigervnc-server 2>/dev/null || true; fi\n"
                                + "command -v vncserver >/dev/null 2>&1 || { echo 'vncserver 未安装成功'; exit 2; }\n"
                                + "mkdir -p /root/.vnc\n"
                                // Fail closed: a missing vncpasswd used to leave the
                                // desktop reachable with no password at all.
                                + "command -v vncpasswd >/dev/null 2>&1 || { echo '缺少 vncpasswd，无法设置 VNC 密码，已中止'; exit 3; }\n"
                                + "printf 'clawroot123\\n' | vncpasswd -f > /root/.vnc/passwd; chmod 600 /root/.vnc/passwd\n"
                                + "printf '#!/bin/sh\\nunset SESSION_MANAGER\\nunset DBUS_SESSION_BUS_ADDRESS\\nexec startxfce4\\n' > /root/.vnc/xstartup\n"
                                + "chmod +x /root/.vnc/xstartup\n"
                                + "printf '#!/bin/sh\\nvncserver :1 -geometry 1280x720 -depth 24 -localhost yes -SecurityTypes VncAuth\\n' > /root/start-desktop.sh\n"
                                + "chmod +x /root/start-desktop.sh\n"
                                + "printf '#!/bin/sh\\nvncserver -kill :1\\n' > /root/stop-desktop.sh\n"
                                + "chmod +x /root/stop-desktop.sh\n"
                                + "echo '桌面已安装：VNC 127.0.0.1:5901，密码 clawroot123（仅本机可连）'\n";
                    }
                }, false));

        list.add(new Tool("desktop-start", "启动桌面 VNC",
                "在保持运行的后台终端里启动 XFCE 的 VNC 服务，客户端连接 127.0.0.1:5901；退出应用会结束桌面。",
                null, false, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n"
                                + "command -v vncserver >/dev/null 2>&1 || { echo '请先运行“安装可视化桌面”'; exit 1; }\n"
                                + "vncserver -list 2>/dev/null | grep -q ':1' && { echo 'VNC 已在运行'; exit 0; }\n"
                                + "if [ ! -f /root/.vnc/passwd ]; then echo '缺少 /root/.vnc/passwd，请先运行“安装可视化桌面”'; exit 1; fi\n"
                                + "vncserver :1 -geometry 1280x720 -depth 24 -localhost yes -SecurityTypes VncAuth\n"
                                + "echo 'VNC 已启动：127.0.0.1:5901（仅本机可连）'\n";
                    }
                }, false));

        list.add(new Tool("desktop-stop", "停止桌面 VNC",
                "停止 :1 上的 VNC 桌面服务。",
                null, false, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "if command -v vncserver >/dev/null 2>&1; then vncserver -kill :1 2>/dev/null || true; echo 'VNC 已停止'; else echo '未安装 VNC'; fi\n";
                    }
                }, false));

        list.add(new Tool("timezone", "设置时区为 Asia/Shanghai",
                "把 /etc/localtime 指向 Asia/Shanghai，并显示容器当前时间。",
                null, false, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n"
                                + "if [ ! -f /usr/share/zoneinfo/Asia/Shanghai ]; then\n"
                                + "  echo '缺少 tzdata，请先安装 tzdata（apt install tzdata / apk add tzdata）'; exit 1;\n"
                                + "fi\n"
                                + "ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime\n"
                                + "date\n";
                    }
                }, false));

        list.add(new Tool("hostname", "修改主机名",
                "写入 /etc/hostname 与 /etc/hosts 的 127.0.1.1 记录，新会话生效。",
                null, false,
                new String[]{"主机名"}, new boolean[]{false},
                new String[]{"例如 clawroot"},
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        String name = shQuote(v[0]);
                        return "set -e\n"
                                + "N=" + name + "\n"
                                + "case \"$N\" in ''|*[!A-Za-z0-9._-]*) echo '主机名非法'; exit 2;; esac\n"
                                + "echo \"$N\" > /etc/hostname\n"
                                + "sed -i '/127\\.0\\.1\\.1/d' /etc/hosts 2>/dev/null || true\n"
                                + "echo \"127.0.1.1 $N\" >> /etc/hosts\n"
                                + "echo \"主机名已设置为 $N\"\n";
                    }
                }, false));

        list.add(new Tool("clean", "清理容器空间",
                "清理包管理器缓存、/tmp 与 /var/tmp，并列出根文件系统占用。",
                null, false, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n"
                                + "command -v apt-get >/dev/null 2>&1 && apt-get clean || true\n"
                                + "command -v apk >/dev/null 2>&1 && rm -rf /var/cache/apk/* || true\n"
                                + "command -v pacman >/dev/null 2>&1 && pacman -Sc --noconfirm || true\n"
                                + "rm -rf /tmp/* /var/tmp/* 2>/dev/null || true\n"
                                + "du -sh / 2>/dev/null | tail -1\n";
                    }
                }, false));

        list.add(new Tool("locale", "安装中文环境",
                "安装中文 locale 与 Noto CJK 字体，生成 zh_CN.UTF-8。",
                "会下载约 300MB 字体与语言包。",
                true, null, null, null,
                new Builder() {
                    @Override
                    public String build(String[] v) {
                        return "set -e\n"
                                + "if command -v apt-get >/dev/null 2>&1; then\n"
                                + "  apt-get update -qq\n"
                                + "  DEBIAN_FRONTEND=noninteractive apt-get install -y locales fonts-noto-cjk\n"
                                + "  sed -i 's/^# *zh_CN.UTF-8/zh_CN.UTF-8/' /etc/locale.gen 2>/dev/null || true\n"
                                + "  locale-gen 2>/dev/null || true\n"
                                + "  echo 'LANG=zh_CN.UTF-8' > /etc/default/locale\n"
                                + "elif command -v apk >/dev/null 2>&1; then\n"
                                + "  apk add font-noto-cjk\n"
                                + "fi\n"
                                + "echo '中文环境已安装（新会话生效）'\n";
                    }
                }, false));

        list.add(new Tool("backup", "备份容器到共享目录",
                "用引擎的 backup 命令把整个容器打包到 Android/media/io.clawroot.app/backups。",
                "容器很大时打包会耗时并占用同等空间。",
                true, null, null, null, null, true));

        return list;
    }

    public static String shQuote(String value) {
        if (value == null) {
            return "''";
        }
        return "'" + value.replace("'", "'\\''") + "'";
    }

    public static boolean validName(String value) {
        return value != null && value.matches("[A-Za-z0-9._-]{1,32}");
    }
}
