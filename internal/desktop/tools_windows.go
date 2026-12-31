//go:build windows

package desktop

import "strings"

type toolSpec struct {
	Title string
	Desc  string
	Need  []string
	Build func(vals []string) string
}

const pmDetect = `if command -v apt-get >/dev/null 2>&1; then PM=apt; elif command -v apk >/dev/null 2>&1; then PM=apk; elif command -v pacman >/dev/null 2>&1; then PM=pacman; elif command -v dnf >/dev/null 2>&1; then PM=dnf; elif command -v zypper >/dev/null 2>&1; then PM=zypper; elif command -v xbps-install >/dev/null 2>&1; then PM=xbps; else PM=; fi
`

func shQuote(v string) string {
	return "'" + strings.ReplaceAll(v, "'", `'\''`) + "'"
}

var toolList = []toolSpec{
	{"配置国内镜像源", "把 apt / apk / pacman（含 MSYS2）的下载地址切换到清华 TUNA 镜像。", nil, func([]string) string {
		return `set -e
changed=0
if [ -d /etc/apt ]; then
  files=$(grep -rlE 'archive\.ubuntu\.com|security\.ubuntu\.com|deb\.debian\.org|security\.debian\.org' /etc/apt 2>/dev/null || true)
  for f in $files; do
    sed -i 's|https\?://archive\.ubuntu\.com|https://mirrors.tuna.tsinghua.edu.cn|g; s|https\?://security\.ubuntu\.com|https://mirrors.tuna.tsinghua.edu.cn|g; s|https\?://deb\.debian\.org|https://mirrors.tuna.tsinghua.edu.cn|g; s|https\?://security\.debian\.org|https://mirrors.tuna.tsinghua.edu.cn|g' "$f"
    changed=1
  done
fi
if [ -f /etc/apk/repositories ]; then
  sed -i 's|https\?://[^/]*/alpine|https://mirrors.tuna.tsinghua.edu.cn/alpine|g' /etc/apk/repositories
  changed=1
fi
if [ -f /etc/pacman.d/mirrorlist ]; then
  sed -i 's|^Server = .*|Server = https://mirrors.tuna.tsinghua.edu.cn/archlinux/$repo/os/$arch|' /etc/pacman.d/mirrorlist
  changed=1
fi
if [ -f /etc/pacman.d/mirrorlist.mingw64 ]; then
  sed -i 's|^Server = .*|Server = https://mirrors.tuna.tsinghua.edu.cn/msys2/mingw/x86_64|' /etc/pacman.d/mirrorlist.mingw64
  changed=1
fi
if [ -f /etc/pacman.d/mirrorlist.msys ]; then
  sed -i 's|^Server = .*|Server = https://mirrors.tuna.tsinghua.edu.cn/msys2/msys/$arch|' /etc/pacman.d/mirrorlist.msys
  changed=1
fi
if [ "$changed" = 1 ]; then echo '已切换为清华 TUNA 镜像'; else echo '未找到可修改的镜像配置'; fi
`
	}},
	{"安装常用命令", "安装 vim、git、curl、wget、htop、tmux、unzip、zip、nano、python3。", nil, func([]string) string {
		return "set -e\n" + pmDetect + `case "$PM" in
  apt) apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y vim git curl wget htop tmux unzip zip nano python3 ;;
  apk) apk update && apk add vim git curl wget htop tmux unzip zip nano python3 ;;
  pacman) pacman -Sy --noconfirm vim git curl wget htop tmux unzip zip nano python ;;
  dnf) dnf install -y vim git curl wget htop tmux unzip zip nano python3 ;;
  zypper) zypper --non-interactive install vim git curl wget htop tmux unzip zip nano python3 ;;
  xbps) xbps-install -Sy vim git curl wget htop tmux unzip zip nano python3 ;;
  *) echo '未识别包管理器'; exit 1 ;;
esac
echo '常用工具安装完成'
`
	}},
	{"安装可视化桌面", "安装 Xorg + XFCE + TigerVNC，安装后用「启动桌面 VNC」启动。", nil, func([]string) string {
		return "set -e\n" + pmDetect + `case "$PM" in
  apt) apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y xfce4 xfce4-terminal dbus-x11 tigervnc-standalone-server ;;
  apk) apk update && apk add xfce4 xfce4-terminal dbus tigervnc ;;
  pacman)
    if [ -n "$MSYSTEM" ] || [ -f /etc/pacman.d/mirrorlist.msys ]; then
      pacman -Sy --noconfirm --needed mingw-w64-x86_64-xorg-server mingw-w64-x86_64-tigervnc mingw-w64-x86_64-xfce4 mingw-w64-x86_64-xfce4-terminal
    else
      pacman -Sy --noconfirm xfce4 xfce4-terminal dbus tigervnc
    fi ;;
  dnf) dnf install -y @xfce-desktop-environment tigervnc-server dbus-x11 ;;
  zypper) zypper --non-interactive install xfce4-desktop xfce4-terminal tigervnc ;;
  xbps) xbps-install -Sy xfce4 xfce4-terminal tigervnc ;;
  *) echo '未识别包管理器'; exit 1 ;;
esac
command -v vncserver >/dev/null 2>&1 || { echo 'vncserver 未安装成功'; exit 2; }
echo '桌面已安装；请用「启动桌面 VNC」启动，然后连接 127.0.0.1:5901'
`
	}},
	{"新建 sudo 用户", "创建一个普通用户并授予 sudo 权限，密码使用你填写的值。", []string{"user", "pass"}, func(v []string) string {
		user := shQuote(v[0])
		pass := shQuote(v[1])
		return fmtSprintf(`set -e
U=%s; P=%s
case "$U" in ''|*[!A-Za-z0-9._-]*) echo '用户名非法'; exit 2;; esac
if ! command -v sudo >/dev/null 2>&1; then
  if command -v apt-get >/dev/null 2>&1; then apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y sudo;
  elif command -v apk >/dev/null 2>&1; then apk add sudo;
  elif command -v pacman >/dev/null 2>&1; then pacman -Sy --noconfirm sudo;
  elif command -v dnf >/dev/null 2>&1; then dnf install -y sudo;
  elif command -v zypper >/dev/null 2>&1; then zypper --non-interactive install sudo;
  elif command -v xbps-install >/dev/null 2>&1; then xbps-install -Sy sudo; fi
fi
if command -v useradd >/dev/null 2>&1; then
  id "$U" >/dev/null 2>&1 || useradd -m -s /bin/bash "$U"
  echo "$U:$P" | chpasswd
  if command -v sudo >/dev/null 2>&1; then
    (usermod -aG sudo "$U" 2>/dev/null || usermod -aG wheel "$U" 2>/dev/null || true)
  fi
else
  id "$U" >/dev/null 2>&1 || adduser -D -s /bin/sh "$U"
  echo "$U:$P" | chpasswd
  addgroup "$U" wheel 2>/dev/null || true
fi
mkdir -p /etc/sudoers.d
echo "$U ALL=(ALL) ALL" > "/etc/sudoers.d/clawroot-$U"
chmod 440 "/etc/sudoers.d/clawroot-$U" 2>/dev/null || true
echo "用户 $U 已创建，并写入 /etc/sudoers.d/clawroot-$U"
`, user, pass)
	}},
	{"修改 root 用户名", "重命名 UID 0（家目录保持 /root）。", []string{"name"}, func(v []string) string {
		name := shQuote(v[0])
		return fmtSprintf(`set -e
N=%s
case "$N" in ''|*[!A-Za-z0-9._-]*) echo '用户名非法'; exit 2;; esac
[ "$N" != root ] || { echo '名称与原来相同'; exit 0; }
grep -q '^root:' /etc/passwd || { echo '未找到 root 账号'; exit 3; }
cp -a /etc/passwd /etc/passwd.clawroot.bak 2>/dev/null || true
[ -f /etc/shadow ] && cp -a /etc/shadow /etc/shadow.clawroot.bak 2>/dev/null || true
sed -i "s/^root:/$N:/" /etc/passwd
[ -f /etc/shadow ] && sed -i "s/^root:/$N:/" /etc/shadow
[ -f /etc/group ] && sed -i "s/^root:/$N:/" /etc/group
[ -f /etc/gshadow ] && sed -i "s/^root:/$N:/" /etc/gshadow
for f in /etc/sudoers /etc/sudoers.d/*; do [ -f "$f" ] && sed -i "s/^root\([[:space:]]\)/$N\1/" "$f" 2>/dev/null || true; done
echo "root 已改名为 $N，家目录保持 /root"
`, name)
	}},
	{"设置时区", "把时区设为 Asia/Shanghai。", nil, func([]string) string {
		return `set -e
if [ ! -f /usr/share/zoneinfo/Asia/Shanghai ]; then echo '缺少 tzdata，请先安装 tzdata'; exit 1; fi
ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime
date
`
	}},
	{"清理空间", "清理包管理器缓存、/tmp 与 /var/tmp。", nil, func([]string) string {
		return `set -e
command -v apt-get >/dev/null 2>&1 && apt-get clean || true
command -v apk >/dev/null 2>&1 && rm -rf /var/cache/apk/* || true
command -v pacman >/dev/null 2>&1 && pacman -Sc --noconfirm || true
command -v dnf >/dev/null 2>&1 && dnf clean all || true
command -v zypper >/dev/null 2>&1 && zypper clean -a || true
rm -rf /tmp/* /var/tmp/* 2>/dev/null || true
du -sh / 2>/dev/null | tail -1
`
	}},
	{"安装中文环境", "安装中文字体，并为 Debian/Ubuntu 生成 zh_CN.UTF-8。", nil, func([]string) string {
		return `set -e
if command -v apt-get >/dev/null 2>&1; then
  apt-get update -qq
  DEBIAN_FRONTEND=noninteractive apt-get install -y locales fonts-noto-cjk
  sed -i 's/^# *zh_CN.UTF-8/zh_CN.UTF-8/' /etc/locale.gen 2>/dev/null || true
  locale-gen 2>/dev/null || true
  echo 'LANG=zh_CN.UTF-8' > /etc/default/locale
elif command -v apk >/dev/null 2>&1; then
  apk add font-noto-cjk
elif command -v pacman >/dev/null 2>&1; then
  if [ -n "$MSYSTEM" ] || [ -f /etc/pacman.d/mirrorlist.msys ]; then
    pacman -Sy --noconfirm --needed mingw-w64-x86_64-noto-fonts
  else
    pacman -Sy --noconfirm noto-fonts-cjk
  fi
elif command -v dnf >/dev/null 2>&1; then
  dnf install -y google-noto-sans-cjk-fonts
else
  echo '当前包管理器未自动支持，请手动安装中文字体；中文环境未自动配置'
  exit 1
fi
echo '中文环境已安装（新会话生效）'
`
	}},
}
