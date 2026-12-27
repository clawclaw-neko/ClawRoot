package cli

import (
	"fmt"
	"os"
	"strings"

	"clawroot/internal/util"
)

var colorOn = os.Getenv("NO_COLOR") == "" && os.Getenv("TERM") != "dumb"

const (
	cReset  = "\x1b[0m"
	cBold   = "\x1b[1m"
	cDim    = "\x1b[2m"
	cRed    = "\x1b[31m"
	cGreen  = "\x1b[32m"
	cYellow = "\x1b[33m"
	cBlue   = "\x1b[34m"
	cCyan   = "\x1b[36m"
)

func paint(code, s string) string {
	if !colorOn {
		return s
	}
	return code + s + cReset
}

func bold(s string) string   { return paint(cBold, s) }
func dim(s string) string    { return paint(cDim, s) }
func green(s string) string  { return paint(cGreen, s) }
func yellow(s string) string { return paint(cYellow, s) }
func red(s string) string    { return paint(cRed, s) }
func cyan(s string) string   { return paint(cCyan, s) }
func blue(s string) string   { return paint(cBlue, s) }

func step(msg string) {
	fmt.Printf("%s %s\n", cyan("*"), msg)
}

func okf(format string, args ...any) {
	fmt.Printf("%s %s\n", green("ok"), fmt.Sprintf(format, args...))
}

func warnf(format string, args ...any) {
	fmt.Printf("%s %s\n", yellow("!"), fmt.Sprintf(format, args...))
}

func errf(format string, args ...any) {
	fmt.Fprintf(os.Stderr, "%s %s\n", red("error"), fmt.Sprintf(format, args...))
}

func progressBar(done, total int64) string {
	if total <= 0 {
		return dim(util.HumanBytes(done))
	}
	pct := float64(done) / float64(total) * 100
	if pct > 100 {
		pct = 100
	}
	width := 24
	filled := int(float64(width) * pct / 100)
	bar := strings.Repeat("#", filled) + strings.Repeat("-", width-filled)
	return fmt.Sprintf("[%s] %5.1f%% %s/%s", bar, pct, util.HumanBytes(done), util.HumanBytes(total))
}

func printProgress(done, total int64) {
	fmt.Printf("\r  %s", progressBar(done, total))
}

func visibleLen(s string) int {
	n := 0
	inEscape := false
	for _, r := range s {
		if inEscape {
			if r == 'm' {
				inEscape = false
			}
			continue
		}
		if r == 0x1b {
			inEscape = true
			continue
		}
		n++
	}
	return n
}

func table(headers []string, rows [][]string) {
	widths := make([]int, len(headers))
	for i, h := range headers {
		widths[i] = visibleLen(h)
	}
	for _, r := range rows {
		for i, cell := range r {
			if i < len(widths) && visibleLen(cell) > widths[i] {
				widths[i] = visibleLen(cell)
			}
		}
	}
	line := func(cells []string) string {
		var b strings.Builder
		for i, cell := range cells {
			if i >= len(widths) {
				break
			}
			b.WriteString(cell)
			if i < len(cells)-1 {
				pad := widths[i] - visibleLen(cell) + 2
				if pad < 1 {
					pad = 1
				}
				b.WriteString(strings.Repeat(" ", pad))
			}
		}
		return b.String()
	}
	head := make([]string, len(headers))
	for i, h := range headers {
		head[i] = bold(h)
	}
	fmt.Println(line(head))
	for _, r := range rows {
		fmt.Println(line(r))
	}
}

func reorderPositional(args []string) []string {
	if len(args) == 0 {
		return args
	}
	first := ""
	for i, a := range args {
		if strings.HasPrefix(a, "-") {
			continue
		}
		first = a
		rest := append([]string{}, args[:i]...)
		rest = append(rest, args[i+1:]...)
		return append(rest, first)
	}
	return args
}
