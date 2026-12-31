//go:build android

package netfix

import _ "unsafe"

// Android apps have no /etc/resolv.conf and Go's pure resolver falls back to
// the loopback nameservers 127.0.0.1:53 / [::1]:53, which are not listening in
// an app sandbox. Replace that fallback with reachable public resolvers.
//
//go:linkname defaultNS net.defaultNS
var defaultNS []string

func init() {
	defaultNS = []string{
		"223.5.5.5:53",
		"223.6.6.6:53",
		"119.29.29.29:53",
		"119.28.28.28:53",
		"8.8.8.8:53",
		"1.1.1.1:53",
		"127.0.0.1:53",
		"[::1]:53",
	}
}
