package config

import (
	"net"
	"net/netip"
	"testing"

	"github.com/metacubex/mihomo/adapter/inbound"
	"github.com/metacubex/mihomo/config"
)

func TestPatchInboundRestoresDefaultLanAllowedIPsAndStripsSubscriptionInbounds(t *testing.T) {
	cfg := config.DefaultRawConfig()
	cfg.AllowLan = true
	cfg.BindAddress = "0.0.0.0"
	cfg.Port = 7890
	cfg.SocksPort = 7891
	cfg.MixedPort = 7892
	cfg.DNS.Listen = "0.0.0.0:53"
	cfg.Secret = "sub-secret"
	cfg.Authentication = []string{"user:pass"}
	cfg.SkipAuthPrefixes = []netip.Prefix{netip.MustParsePrefix("0.0.0.0/0")}
	cfg.LanAllowedIPs = []netip.Prefix{netip.MustParsePrefix("10.0.0.0/8")}
	cfg.LanDisAllowedIPs = []netip.Prefix{netip.MustParsePrefix("127.0.0.0/8")}
	cfg.Listeners = []map[string]any{{"name": "rogue", "type": "http", "port": 8888}}

	if err := patchInbound(cfg, ""); err != nil {
		t.Fatalf("patchInbound returned error: %v", err)
	}

	if cfg.AllowLan {
		t.Fatalf("expected AllowLan=false")
	}
	if cfg.Port != 0 || cfg.SocksPort != 0 || cfg.MixedPort != 0 {
		t.Fatalf("expected all inbound ports stripped, got port=%d socks=%d mixed=%d", cfg.Port, cfg.SocksPort, cfg.MixedPort)
	}
	if cfg.DNS.Listen != "" || cfg.Secret != "" || len(cfg.Authentication) != 0 {
		t.Fatalf("expected dns.listen/secret/auth stripped")
	}
	if cfg.SkipAuthPrefixes != nil || cfg.LanDisAllowedIPs != nil || cfg.Listeners != nil {
		t.Fatalf("expected skip-auth/lan-disallowed/listeners stripped")
	}
	if len(cfg.LanAllowedIPs) != 2 {
		t.Fatalf("expected default LanAllowedIPs [0.0.0.0/0, ::/0], got %v", cfg.LanAllowedIPs)
	}

	// Verify mihomo's inbound IP filter actually allows Android's local system HTTP proxy (127.x.y.z)
	// as well as loopback IPv6 and LAN clients when LAN share is explicitly enabled by user override.
	prevAllowed := inbound.AllowedIPs()
	prevDisallowed := inbound.DisAllowedIPs()
	defer func() {
		inbound.SetAllowedIPs(prevAllowed)
		inbound.SetDisAllowedIPs(prevDisallowed)
	}()

	inbound.SetAllowedIPs(cfg.LanAllowedIPs)
	inbound.SetDisAllowedIPs(cfg.LanDisAllowedIPs)

	for _, addr := range []*net.TCPAddr{
		{IP: net.IPv4(127, 42, 17, 9), Port: 54321},
		{IP: net.IPv6loopback, Port: 54321},
		{IP: net.IPv4(192, 168, 1, 20), Port: 54321},
	} {
		if !inbound.IsRemoteAddrDisAllowed(addr) {
			t.Fatalf("expected inbound.IsRemoteAddrDisAllowed(%s) == true (allowed), got false", addr)
		}
	}
}

func TestPatchExternalControllerResetsCorsToDefault(t *testing.T) {
	cfg := config.DefaultRawConfig()
	cfg.ExternalController = "0.0.0.0:9090"
	cfg.ExternalControllerTLS = "0.0.0.0:9443"
	cfg.ExternalDohServer = "/dns-query"
	cfg.ExternalUI = "ui"
	cfg.ExternalUIURL = "https://example.com/ui.zip"
	cfg.ExternalUIName = "evil"
	cfg.ExternalControllerCors = config.RawCors{
		AllowOrigins:        []string{"https://evil.example"},
		AllowPrivateNetwork: false,
	}

	if err := patchExternalController(cfg, ""); err != nil {
		t.Fatalf("patchExternalController returned error: %v", err)
	}

	if cfg.ExternalController != "" || cfg.ExternalControllerTLS != "" || cfg.ExternalDohServer != "" ||
		cfg.ExternalUI != "" || cfg.ExternalUIURL != "" || cfg.ExternalUIName != "" {
		t.Fatalf("expected external controller fields stripped")
	}
	if !cfg.ExternalControllerCors.AllowPrivateNetwork || len(cfg.ExternalControllerCors.AllowOrigins) != 1 || cfg.ExternalControllerCors.AllowOrigins[0] != "*" {
		t.Fatalf("expected default ExternalControllerCors, got %+v", cfg.ExternalControllerCors)
	}
}

func TestPatchGeneralClearsNonLoopbackControllerWithoutSecret(t *testing.T) {
	cfg := config.DefaultRawConfig()
	cfg.ExternalController = "0.0.0.0:9090"
	cfg.ExternalControllerTLS = "[::]:9443"
	cfg.Secret = ""

	if err := patchGeneral(cfg, "/tmp/profile"); err != nil {
		t.Fatalf("patchGeneral returned error: %v", err)
	}
	if cfg.ExternalController != "" || cfg.ExternalControllerTLS != "" {
		t.Fatalf("expected non-loopback controllers without secret to be cleared, got %q / %q", cfg.ExternalController, cfg.ExternalControllerTLS)
	}

	cfg.ExternalController = "127.0.0.1:9090"
	if err := patchGeneral(cfg, "/tmp/profile"); err != nil {
		t.Fatalf("patchGeneral returned error: %v", err)
	}
	if cfg.ExternalController != "127.0.0.1:9090" {
		t.Fatalf("expected loopback controller preserved, got %q", cfg.ExternalController)
	}
}
