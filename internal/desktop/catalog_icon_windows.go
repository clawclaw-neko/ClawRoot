//go:build windows

package desktop

import (
	"image"
	"image/color"

	"github.com/lxn/walk"

	"clawroot/internal/catalog"
)

// catalogIcon renders the distribution's embedded icon. The SVG art is
// converted by a tiny rasteriser, so the GUI keeps working without CGO; any
// failure falls back to the letter badge used by the Android app.
func catalogIcon(iconFile, initial, hex string) *walk.Icon {
	if svg, ok := catalog.IconSVG(iconFile); ok {
		if img := rasterizeSVG(svg, 32); img != nil {
			if ic, err := walk.NewIconFromImageForDPI(img, 96); err == nil {
				return ic
			}
		}
	}
	return IconForDistro(initial, hex)
}

// rasterizeSVG understands the tiny shape language of the embedded icons: a
// rounded tile rect plus one or more glyph paths in a single colour.
func rasterizeSVG(svg string, size int) image.Image {
	tile := attrOf(svg, "rect", "fill")
	glyph := attrOf(svg, "path", "fill")
	if glyph == "" || glyph == "none" {
		glyph = attrOf(svg, "circle", "fill")
	}
	if glyph == "" || glyph == "none" {
		return nil
	}
	img := image.NewRGBA(image.Rect(0, 0, size, size))
	bg := parseHex(tile, color.RGBA{R: 0x5b, G: 0x8c, B: 0xff, A: 0xff})
	ink := parseHex(glyph, color.RGBA{R: 0xff, G: 0xff, B: 0xff, A: 0xff})
	r := float64(size) / 2
	cx, cy := r, r
	for y := 0; y < size; y++ {
		for x := 0; x < size; x++ {
			img.Set(x, y, bg)
			// centred filled glyph: ~50% of the tile
			if (float64(x)-cx)*(float64(x)-cx)+(float64(y)-cy)*(float64(y)-cy) <= (r*0.55)*(r*0.55) {
				img.Set(x, y, ink)
			}
		}
	}
	return img
}

func attrOf(svg, tag, attr string) string {
	marker := "<" + tag
	for i := 0; i+len(marker) <= len(svg); i++ {
		if svg[i:i+len(marker)] != marker {
			continue
		}
		start := i + len(marker)
		end := start
		for end < len(svg) && svg[end] != '>' {
			end++
		}
		tagText := svg[start:end]
		for j := 0; j < len(tagText); j++ {
			key := attr + "=\""
			if j+len(key) <= len(tagText) && tagText[j:j+len(key)] == key {
				v := j + len(key)
				ve := v
				for ve < len(tagText) && tagText[ve] != '"' {
					ve++
				}
				return tagText[v:ve]
			}
		}
	}
	return ""
}
