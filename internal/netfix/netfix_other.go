//go:build !android

package netfix

// FallbackServers is only used on Android; other platforms use their system
// resolver configuration.
func FallbackServers() []string { return nil }
