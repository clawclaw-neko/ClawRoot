package container

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/util"
)

type repoRule struct {
	from string
	to   string
}

var repoRules = map[string][]repoRule{
	"debian": {
		{"http://deb.debian.org/debian", "{m}"},
		{"https://deb.debian.org/debian", "{m}"},
		{"http://ftp.debian.org/debian", "{m}"},
		{"http://security.debian.org/debian-security", "{m}-security"},
		{"https://security.debian.org/debian-security", "{m}-security"},
	},
	"ubuntu": {
		{"http://archive.ubuntu.com/ubuntu", "{m}"},
		{"https://archive.ubuntu.com/ubuntu", "{m}"},
		{"http://security.ubuntu.com/ubuntu", "{m}"},
		{"http://ports.ubuntu.com/ubuntu-ports", "{m}-ports"},
		{"https://ports.ubuntu.com/ubuntu-ports", "{m}-ports"},
		{"http://old-releases.ubuntu.com/ubuntu", "{m}"},
	},
	"kali": {
		{"http://http.kali.org/kali", "{m}"},
		{"https://http.kali.org/kali", "{m}"},
		{"https://kali.download/kali", "{m}"},
		{"http://kali.download/kali", "{m}"},
	},
	"devuan": {
		{"http://deb.devuan.org/merged", "{m}"},
		{"http://pkgmaster.devuan.org/devuan", "{m}"},
		{"https://deb.devuan.org/merged", "{m}"},
	},
	"alpine": {
		{"https://dl-cdn.alpinelinux.org/alpine", "{m}"},
		{"http://dl-cdn.alpinelinux.org/alpine", "{m}"},
	},
	"archlinux": {
		{"https://geo.mirror.pkgbuild.com/archlinux", "{m}"},
		{"https://geo.mirror.pkgbuild.com", "{m}"},
		{"https://mirror.rackspace.com/archlinux", "{m}"},
		{"http://mirror.rackspace.com/archlinux", "{m}"},
	},
	"voidlinux": {
		{"https://repo-default.voidlinux.org", "{m}"},
		{"http://repo-default.voidlinux.org", "{m}"},
		{"https://repo-fi.voidlinux.org", "{m}"},
	},
	"opensuse": {
		{"http://download.opensuse.org", "{m}"},
		{"https://download.opensuse.org", "{m}"},
	},
	"openeuler": {
		{"http://repo.openeuler.org", "{m}"},
		{"https://repo.openeuler.org", "{m}"},
	},
	"openwrt": {
		{"https://downloads.openwrt.org", "{m}"},
		{"http://downloads.openwrt.org", "{m}"},
	},
	"nixos": {
		{"https://cache.nixos.org", "{m}/store"},
		{"http://cache.nixos.org", "{m}/store"},
	},
	"alt": {
		{"http://ftp.altlinux.org/pub/distributions/ALTLinux", "{m}"},
		{"https://ftp.altlinux.org/pub/distributions/ALTLinux", "{m}"},
	},
	"oracle": {
		{"https://yum.oracle.com", "{m}"},
		{"http://yum.oracle.com", "{m}"},
	},
	"almalinux": {
		{"https://repo.almalinux.org/almalinux", "{m}"},
		{"http://repo.almalinux.org/almalinux", "{m}"},
		{"https://mirrors.almalinux.org", "{m}"},
	},
	"rockylinux": {
		{"https://dl.rockylinux.org/pub/rocky", "{m}"},
		{"http://dl.rockylinux.org/pub/rocky", "{m}"},
	},
	"centos": {
		{"https://mirror.stream.centos.org", "{m}"},
		{"http://mirror.stream.centos.org", "{m}"},
	},
	"fedora": {
		{"https://dl.fedoraproject.org/pub/fedora/linux", "{m}"},
		{"http://dl.fedoraproject.org/pub/fedora/linux", "{m}"},
	},
}

var dnfTemplates = map[string]map[string]string{
	"fedora": {
		"fedora":  "{m}/releases/$releasever/Everything/$basearch/os/",
		"updates": "{m}/updates/$releasever/Everything/$basearch/",
	},
	"almalinux": {
		"baseos":    "{m}/$releasever/BaseOS/$basearch/os/",
		"appstream": "{m}/$releasever/AppStream/$basearch/os/",
		"crb":       "{m}/$releasever/CRB/$basearch/os/",
		"extras":    "{m}/$releasever/extras/$basearch/os/",
		"highavail": "{m}/$releasever/HighAvailability/$basearch/os/",
	},
	"rockylinux": {
		"baseos":    "{m}/$releasever/BaseOS/$basearch/os/",
		"appstream": "{m}/$releasever/AppStream/$basearch/os/",
		"crb":       "{m}/$releasever/CRB/$basearch/os/",
		"extras":    "{m}/$releasever/extras/$basearch/os/",
		"highavail": "{m}/$releasever/HighAvailability/$basearch/os/",
	},
	"openeuler": {
		"os":         "{m}/openEuler-$releasever/OS/$basearch/",
		"everything": "{m}/openEuler-$releasever/everything/$basearch/",
	},
}

func Resolvers(region string) []string {
	if region == "global" {
		return []string{"1.1.1.1", "8.8.8.8", "9.9.9.9"}
	}
	return []string{"223.5.5.5", "119.29.29.29", "180.76.76.76"}
}

func Patch(rootfs string, c *Container, d *catalog.Distro, prov catalog.Provider, cfg config.Config) (string, error) {
	if err := prepareDirs(rootfs); err != nil {
		return "", err
	}
	if err := writeBaseFiles(rootfs, c.Name, d, cfg); err != nil {
		return "", err
	}
	applied := ""
	if prov.Base != "" && d.RepoPath != "" {
		m := strings.TrimRight(prov.Base, "/") + prov.RepoPath(d.RepoPath)
		n, err := rewriteRepos(rootfs, d, m)
		if err != nil {
			return "", err
		}
		if n > 0 {
			applied = m
		}
	}
	return applied, nil
}

func prepareDirs(rootfs string) error {
	dirs := map[string]os.FileMode{
		"proc": 0o555, "sys": 0o555, "dev": 0o755, "tmp": 0o1777, "run": 0o755,
		"run/lock": 0o1777, "var/tmp": 0o1777, "root": 0o700, "mnt": 0o755,
		"dev/shm": 0o1777, "etc": 0o755, "home": 0o755, "var/log": 0o755,
	}
	for rel, mode := range dirs {
		p := filepath.Join(rootfs, rel)
		if err := util.EnsureDir(p); err != nil {
			return err
		}
		if err := os.Chmod(p, mode); err != nil {
			return err
		}
	}
	return nil
}

func writeBaseFiles(rootfs, name string, d *catalog.Distro, cfg config.Config) error {
	var b strings.Builder
	// cfg.Region is "auto" by default, which never equals "global", so passing the
	// raw value gave every container the CN resolvers even outside China.
	for _, ns := range Resolvers(EffectiveRegion(cfg)) {
		b.WriteString("nameserver " + ns + "\n")
	}
	resolv := []byte(b.String())
	if err := util.AtomicWrite(filepath.Join(rootfs, "etc/resolv.conf"), resolv, 0o644); err != nil {
		return err
	}
	hosts := "127.0.0.1\tlocalhost\n::1\tlocalhost ip6-localhost\n127.0.1.1\tclawroot-" + name + "\n"
	if err := util.AtomicWrite(filepath.Join(rootfs, "etc/hosts"), []byte(hosts), 0o644); err != nil {
		return err
	}
	if !util.Exists(filepath.Join(rootfs, "etc/hostname")) {
		if err := util.AtomicWrite(filepath.Join(rootfs, "etc/hostname"), []byte("clawroot-"+name+"\n"), 0o644); err != nil {
			return err
		}
	}
	ensureIdentityFiles(rootfs)
	env := "LANG=C.UTF-8\n"
	if err := util.AtomicWrite(filepath.Join(rootfs, "etc/environment"), []byte(env), 0o644); err != nil {
		return err
	}
	shell := d.Shell
	if shell == "" {
		shell = "/bin/sh"
	}
	rc := fmt.Sprintf(`export PS1='\[\e[1;32m\]root@localhost\[\e[0m\]:\[\e[1;34m\]\w\[\e[0m\]\$ '
export TERM="${TERM:-xterm-256color}"
export LANG="${LANG:-C.UTF-8}"
# User startup file: runs once per login shell when enabled.
if [ -f /root/.clawroot/startup.sh ] && [ ! -f /root/.clawroot/startup.off ] && [ -z "$CLAWROOT_STARTUP_DONE" ]; then
  export CLAWROOT_STARTUP_DONE=1
  . /root/.clawroot/startup.sh
fi
`)
	_ = shell
	if d.ID == "alpine" || d.ID == "openwrt" || d.ID == "busybox" {
		rc = "export PS1='root@localhost:\\w\\$ '\nexport LANG=C.UTF-8\n" +
			"[ -f /root/.clawroot/startup.sh ] && [ ! -f /root/.clawroot/startup.off ] && [ -z \"$CLAWROOT_STARTUP_DONE\" ] && { export CLAWROOT_STARTUP_DONE=1; . /root/.clawroot/startup.sh; }\n"
	}
	for _, rcfile := range []string{".bashrc", ".bash_profile", ".profile"} {
		p := filepath.Join(rootfs, "root", rcfile)
		if err := util.AtomicWrite(p, []byte(rc), 0o644); err != nil {
			return err
		}
	}
	return nil
}

func ensureIdentityFiles(rootfs string) {
	passwd := filepath.Join(rootfs, "etc/passwd")
	if !util.Exists(passwd) {
		util.AtomicWrite(passwd, []byte("root:x:0:0:root:/root:/bin/sh\nnobody:x:65534:65534:nobody:/nonexistent:/sbin/nologin\n"), 0o644)
	}
	group := filepath.Join(rootfs, "etc/group")
	if !util.Exists(group) {
		util.AtomicWrite(group, []byte("root:x:0:\nnogroup:x:65534:\n"), 0o644)
	}
	shadow := filepath.Join(rootfs, "etc/shadow")
	if !util.Exists(shadow) {
		util.AtomicWrite(shadow, []byte("root::19900:0:99999:7:::\n"), 0o600)
	}
}

func rewriteRepos(rootfs string, d *catalog.Distro, mirrorBase string) (int, error) {
	rules := repoRules[d.ID]
	tmpls := dnfTemplates[d.ID]
	if len(rules) == 0 && len(tmpls) == 0 {
		return 0, nil
	}
	changed := 0
	err := filepath.Walk(filepath.Join(rootfs, "etc"), func(p string, info os.FileInfo, err error) error {
		if err != nil || info == nil || !info.Mode().IsRegular() {
			return nil
		}
		if info.Size() > 1<<20 {
			return nil
		}
		data, rerr := os.ReadFile(p)
		if rerr != nil {
			return nil
		}
		text := string(data)
		orig := text
		for _, r := range rules {
			target := strings.ReplaceAll(r.to, "{m}", mirrorBase)
			text = strings.ReplaceAll(text, r.from, target)
		}
		if len(tmpls) > 0 && strings.HasSuffix(p, ".repo") {
			for id, tmpl := range tmpls {
				text = applyDnfTemplate(text, id, strings.ReplaceAll(tmpl, "{m}", mirrorBase))
			}
		}
		if text != orig {
			mode := info.Mode().Perm()
			if werr := util.AtomicWrite(p, []byte(text), mode); werr != nil {
				return nil
			}
			changed++
		}
		return nil
	})
	return changed, err
}

func applyDnfTemplate(text, repoID, baseurl string) string {
	lines := strings.Split(text, "\n")
	inSection := false
	for i, line := range lines {
		trimmed := strings.TrimSpace(line)
		if strings.HasPrefix(trimmed, "[") && strings.HasSuffix(trimmed, "]") {
			name := strings.Trim(trimmed, "[]")
			inSection = strings.Contains(strings.ToLower(name), strings.ToLower(repoID)) && !strings.Contains(strings.ToLower(name), "debug")
			continue
		}
		if !inSection {
			continue
		}
		low := strings.ToLower(trimmed)
		if strings.HasPrefix(low, "metalink=") || strings.HasPrefix(low, "mirrorlist=") {
			lines[i] = "baseurl=" + baseurl
			continue
		}
		if strings.HasPrefix(low, "baseurl=") {
			lines[i] = "baseurl=" + baseurl
		}
	}
	return strings.Join(lines, "\n")
}
