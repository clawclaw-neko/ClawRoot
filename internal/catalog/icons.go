package catalog

import (
	_ "embed"
	"strings"
)

//go:embed icons/alpine.svg
var iconAlpine string

//go:embed icons/arch.svg
var iconArch string

//go:embed icons/debian.svg
var iconDebian string

//go:embed icons/ubuntu.svg
var iconUbuntu string

//go:embed icons/fedora.svg
var iconFedora string

//go:embed icons/centos.svg
var iconCentOS string

//go:embed icons/kali.svg
var iconKali string

//go:embed icons/opensuse.svg
var iconOpenSUSE string

//go:embed icons/nixos.svg
var iconNixOS string

//go:embed icons/openwrt.svg
var iconOpenWrt string

//go:embed icons/almalinux.svg
var iconAlmaLinux string

//go:embed icons/rockylinux.svg
var iconRocky string

//go:embed icons/msys2.svg
var iconMSYS2 string

//go:embed icons/openeuler.svg
var iconOpenEuler string

//go:embed icons/oracle.svg
var iconOracle string

//go:embed icons/void.svg
var iconVoid string

//go:embed icons/devuan.svg
var iconDevuan string

//go:embed icons/alt.svg
var iconAlt string

//go:embed icons/busybox.svg
var iconBusyBox string

var icons = map[string]string{
	"alpine":     iconAlpine,
	"arch":       iconArch,
	"debian":     iconDebian,
	"ubuntu":     iconUbuntu,
	"fedora":     iconFedora,
	"centos":     iconCentOS,
	"kali":       iconKali,
	"opensuse":   iconOpenSUSE,
	"nixos":      iconNixOS,
	"openwrt":    iconOpenWrt,
	"almalinux":  iconAlmaLinux,
	"rockylinux": iconRocky,
	"msys2":      iconMSYS2,
	"openeuler":  iconOpenEuler,
	"oracle":     iconOracle,
	"void":       iconVoid,
	"devuan":     iconDevuan,
	"alt":        iconAlt,
	"busybox":    iconBusyBox,
}

// IconSVG returns the embedded vector icon of a distribution, if it has one.
func IconSVG(iconFile string) (string, bool) {
	s, ok := icons[strings.ToLower(iconFile)]
	return s, ok
}

// IconNames lists the embedded icon names.
func IconNames() []string {
	out := make([]string, 0, len(icons))
	for k := range icons {
		out = append(out, k)
	}
	return out
}
