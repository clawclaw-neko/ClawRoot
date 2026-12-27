//go:build windows

package desktop

import (
	"fmt"
	"image"
	"image/color"
	"math"

	"github.com/lxn/walk"
)

// IconForDistro renders the per-container badge: the distribution initial on
// its brand colour, the same visual language the Android app uses.
func IconForDistro(icon string, hex string) *walk.Icon {
	const size = 32
	img := image.NewRGBA(image.Rect(0, 0, size, size))
	fill := parseHex(hex, color.RGBA{0x5b, 0x8c, 0xff, 0xff})
	r := float64(size)/2 - 1
	cx, cy := float64(size)/2, float64(size)/2
	for y := 0; y < size; y++ {
		for x := 0; x < size; x++ {
			dx, dy := float64(x)+0.5-cx, float64(y)+0.5-cy
			if math.Hypot(dx, dy) <= r {
				img.Set(x, y, fill)
			}
		}
	}
	glyph := "?"
	if icon != "" {
		glyph = string([]rune(icon)[0])
	}
	drawGlyph(img, glyph, color.RGBA{0x06, 0x10, 0x1f, 0xff})
	ic, err := walk.NewIconFromImageForDPI(img, 96)
	if err != nil {
		return walk.IconApplication()
	}
	return ic
}

func parseHex(s string, fallback color.RGBA) color.RGBA {
	if len(s) == 7 && s[0] == '#' {
		var v uint32
		if _, err := fmt.Sscanf(s[1:], "%06x", &v); err == nil {
			return color.RGBA{uint8(v >> 16), uint8(v >> 8), uint8(v), 0xff}
		}
	}
	return fallback
}

// drawGlyph paints a 3x5 bitmap font so the binary stays free of font files.
func drawGlyph(img *image.RGBA, ch string, ink color.RGBA) {
	glyphs := map[string][5]string{
		"A": {"01110", "10001", "11111", "10001", "10001"},
		"B": {"11110", "10001", "11110", "10001", "11110"},
		"C": {"01111", "10000", "10000", "10000", "01111"},
		"D": {"11110", "10001", "10001", "10001", "11110"},
		"E": {"11111", "10000", "11110", "10000", "11111"},
		"K": {"10001", "10010", "11100", "10010", "10001"},
		"M": {"10001", "11011", "10101", "10001", "10001"},
		"O": {"01110", "10001", "10001", "10001", "01110"},
		"R": {"11110", "10001", "11110", "10010", "10001"},
		"T": {"11111", "00100", "00100", "00100", "00100"},
		"U": {"10001", "10001", "10001", "10001", "01110"},
		"V": {"10001", "10001", "10001", "01010", "00100"},
		"X": {"10001", "01010", "00100", "01010", "10001"},
		"Y": {"10001", "01010", "00100", "00100", "00100"},
		"Z": {"11111", "00010", "00100", "01000", "11111"},
	}
	rows, ok := glyphs[ch]
	if !ok {
		rows = glyphs["U"]
	}
	const scale = 4
	x0 := (32 - 5*scale) / 2
	y0 := (32 - 5*scale) / 2
	for y, row := range rows {
		for x, bit := range row {
			if bit != '1' {
				continue
			}
			for dy := 0; dy < scale; dy++ {
				for dx := 0; dx < scale; dx++ {
					img.Set(x0+x*scale+dx, y0+y*scale+dy, ink)
				}
			}
		}
	}
}

func newAppIcon() *walk.Icon {
	img := image.NewRGBA(image.Rect(0, 0, 32, 32))
	for y := 0; y < 32; y++ {
		for x := 0; x < 32; x++ {
			t := float64(x+y) / 64
			img.Set(x, y, color.RGBA{
				R: uint8(0x3b + (0x22-0x3b)*t),
				G: uint8(0x82 + (0xd3-0x82)*t),
				B: uint8(0xf6 + (0xee-0xf6)*t),
				A: 0xff,
			})
		}
	}
	drawGlyph(img, "T", color.RGBA{0xff, 0xff, 0xff, 0xff})
	ic, err := walk.NewIconFromImageForDPI(img, 96)
	if err != nil {
		return walk.IconApplication()
	}
	return ic
}
