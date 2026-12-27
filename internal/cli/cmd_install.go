package cli

import (
	"flag"
	"fmt"
	"os"

	"clawroot/internal/catalog"
	"clawroot/internal/container"
	"clawroot/internal/i18n"
	"clawroot/internal/util"
)

func cmdInstall(args []string) int {
	fs := flag.NewFlagSet("install", flag.ContinueOnError)
	name := fs.String("name", "", "container name")
	mirrorID := fs.String("mirror", "", "mirror id (tuna, nju, hf, tencent, lxc, ...)")
	region := fs.String("region", "", "cn, global or auto")
	arch := fs.String("arch", "", "override architecture")
	release := fs.String("release", "", "release name")
	quiet := fs.Bool("quiet", false, "less output")
	if err := fs.Parse(reorderPositional(args)); err != nil {
		return 2
	}
	rest := fs.Args()
	if len(rest) == 0 {
		errf("usage: clawroot install <distro>[:release]")
		return 2
	}
	spec := rest[0]
	d := *arch
	_ = d
	logf := func(format string, a ...any) {
		if *quiet {
			return
		}
		fmt.Println(dim(fmt.Sprintf(format, a...)))
	}
	lastStage := ""
	stage := func(st string, done, total int64) {
		switch st {
		case "download":
			if total > 0 && done > 0 {
				printProgress(done, total)
			}
		default:
			if lastStage == "download" {
				fmt.Println()
			}
			if st != lastStage {
				switch st {
				case "finalize":
					step("finalizing image")
				}
			}
		}
		lastStage = st
	}
	id, rel := container.SplitSpec(spec)
	step(fmt.Sprintf("%s %s", i18n.T("install.resolving", id), dim("arch "+catalog.Arch())))
	c, err := container.Install(container.InstallOptions{
		Name:     *name,
		Distro:   id,
		Release:  *release,
		Region:   *region,
		MirrorID: *mirrorID,
		Arch:     *arch,
		Log:      logf,
		Stage:    stage,
	})
	if lastStage == "download" {
		fmt.Println()
	}
	if err != nil {
		errf("%v", err)
		return 1
	}
	_ = rel
	okf("%s", i18n.T("install.done", c.Name))
	fmt.Printf("  %s %s %s %s\n", dim("distro"), c.Meta.Title, c.Meta.Release, dim(c.Meta.Arch))
	fmt.Printf("  %s %s\n", dim("mirror"), c.Meta.Provider)
	fmt.Printf("  %s %s\n", dim("path"), c.Rootfs)
	fmt.Printf("  %s %s\n", dim("size"), util.HumanBytes(c.Meta.TotalSize))
	if c.Meta.RepoMirror != "" {
		fmt.Printf("  %s %s\n", dim("packages"), c.Meta.RepoMirror)
	}
	fmt.Printf("\n%s\n", bold("clawroot login "+c.Name))
	os.Stdout.Sync()
	return 0
}
