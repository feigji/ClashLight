package config

import (
	"net/netip"
	"reflect"
	"testing"

	"github.com/metacubex/mihomo/config"
	LC "github.com/metacubex/mihomo/listener/config"
)

func TestPatchExternalControllerAndPipelinePreserveSubscriptionFields(t *testing.T) {
	ClearOverride(OverrideSlotSession)
	defer ClearOverride(OverrideSlotSession)

	cfg := config.DefaultRawConfig()
	cfg.AllowLan = true
	cfg.BindAddress = "0.0.0.0"
	cfg.Port = 7890
	cfg.SocksPort = 7891
	cfg.MixedPort = 7892
	cfg.RedirPort = 7893
	cfg.TProxyPort = 7894
	cfg.Authentication = []string{"user:placeholder"}
	cfg.SkipAuthPrefixes = []netip.Prefix{netip.MustParsePrefix("192.168.0.0/16")}
	cfg.LanAllowedIPs = []netip.Prefix{netip.MustParsePrefix("10.0.0.0/8")}
	cfg.LanDisAllowedIPs = []netip.Prefix{netip.MustParsePrefix("10.0.0.1/32")}
	cfg.Listeners = []map[string]any{
		{"name": "http-in", "type": "http", "port": 8080},
		{"name": "socks-in", "type": "socks", "port": 1080},
	}
	cfg.Tunnels = []LC.Tunnel{
		{
			Network: []string{"tcp"},
			Address: "127.0.0.1:18080",
			Target:  "example.invalid:443",
			Proxy:   "DIRECT",
		},
	}
	cfg.DNS.Enable = true
	cfg.DNS.Listen = "0.0.0.0:1053"
	cfg.TuicServer = config.RawTuicServer{
		Enable: true,
		Listen: "0.0.0.0:1443",
		Token:  []string{"placeholder-token"},
	}
	cfg.ShadowSocksConfig = "ss://placeholder"
	cfg.VmessConfig = "vmess://placeholder"
	cfg.ExternalController = "0.0.0.0:9090"
	cfg.ExternalControllerTLS = "0.0.0.0:9443"
	cfg.ExternalControllerUnix = "/tmp/placeholder.sock"
	cfg.ExternalControllerPipe = "placeholder-pipe"
	cfg.ExternalDohServer = "/dns-query"
	cfg.ExternalUI = "placeholder-ui"
	cfg.ExternalUIURL = "https://example.invalid/ui.zip"
	cfg.ExternalUIName = "placeholder-ui-name"
	cfg.ExternalControllerCors = config.RawCors{
		AllowOrigins:        []string{"https://example.invalid"},
		AllowPrivateNetwork: false,
	}
	cfg.Secret = "placeholder-secret"
	cfg.Proxy = []map[string]any{
		{"name": "placeholder-node", "type": "direct"},
	}

	if err := patchExternalController(cfg, ""); err != nil {
		t.Fatalf("patchExternalController returned error: %v", err)
	}

	if cfg.ExternalController != "" || cfg.ExternalControllerTLS != "" {
		t.Fatalf("expected ExternalController and ExternalControllerTLS cleared, got %q / %q",
			cfg.ExternalController, cfg.ExternalControllerTLS)
	}

	assertPreserved := func(stage string) {
		t.Helper()
		if !cfg.AllowLan {
			t.Fatalf("%s: expected AllowLan preserved as true", stage)
		}
		if cfg.BindAddress != "0.0.0.0" {
			t.Fatalf("%s: expected BindAddress preserved, got %q", stage, cfg.BindAddress)
		}
		if cfg.Port != 7890 || cfg.SocksPort != 7891 || cfg.MixedPort != 7892 ||
			cfg.RedirPort != 7893 || cfg.TProxyPort != 7894 {
			t.Fatalf("%s: expected ports preserved, got %d/%d/%d/%d/%d",
				stage, cfg.Port, cfg.SocksPort, cfg.MixedPort, cfg.RedirPort, cfg.TProxyPort)
		}
		if !reflect.DeepEqual(cfg.Authentication, []string{"user:placeholder"}) {
			t.Fatalf("%s: expected Authentication preserved, got %v", stage, cfg.Authentication)
		}
		if len(cfg.SkipAuthPrefixes) != 1 || cfg.SkipAuthPrefixes[0].String() != "192.168.0.0/16" {
			t.Fatalf("%s: expected SkipAuthPrefixes preserved, got %v", stage, cfg.SkipAuthPrefixes)
		}
		if len(cfg.LanAllowedIPs) != 1 || cfg.LanAllowedIPs[0].String() != "10.0.0.0/8" {
			t.Fatalf("%s: expected LanAllowedIPs preserved, got %v", stage, cfg.LanAllowedIPs)
		}
		if len(cfg.LanDisAllowedIPs) != 1 || cfg.LanDisAllowedIPs[0].String() != "10.0.0.1/32" {
			t.Fatalf("%s: expected LanDisAllowedIPs preserved, got %v", stage, cfg.LanDisAllowedIPs)
		}
		if len(cfg.Listeners) != 2 {
			t.Fatalf("%s: expected non-filtered Listeners preserved, got %v", stage, cfg.Listeners)
		}
		if len(cfg.Tunnels) != 1 || cfg.Tunnels[0].Address != "127.0.0.1:18080" {
			t.Fatalf("%s: expected Tunnels preserved, got %v", stage, cfg.Tunnels)
		}
		if cfg.DNS.Listen != "0.0.0.0:1053" {
			t.Fatalf("%s: expected DNS.Listen preserved, got %q", stage, cfg.DNS.Listen)
		}
		if !cfg.TuicServer.Enable || cfg.TuicServer.Listen != "0.0.0.0:1443" {
			t.Fatalf("%s: expected TuicServer preserved, got %+v", stage, cfg.TuicServer)
		}
		if cfg.ShadowSocksConfig != "ss://placeholder" || cfg.VmessConfig != "vmess://placeholder" {
			t.Fatalf("%s: expected ss/vmess inbound configs preserved, got %q / %q",
				stage, cfg.ShadowSocksConfig, cfg.VmessConfig)
		}
		if cfg.ExternalControllerUnix != "/tmp/placeholder.sock" || cfg.ExternalControllerPipe != "placeholder-pipe" {
			t.Fatalf("%s: expected unix/pipe controller preserved, got %q / %q",
				stage, cfg.ExternalControllerUnix, cfg.ExternalControllerPipe)
		}
		if cfg.ExternalDohServer != "/dns-query" ||
			cfg.ExternalUI != "placeholder-ui" ||
			cfg.ExternalUIURL != "https://example.invalid/ui.zip" ||
			cfg.ExternalUIName != "placeholder-ui-name" {
			t.Fatalf("%s: expected ExternalDoh/UI fields preserved, got doh=%q ui=%q url=%q name=%q",
				stage, cfg.ExternalDohServer, cfg.ExternalUI, cfg.ExternalUIURL, cfg.ExternalUIName)
		}
		if cfg.ExternalControllerCors.AllowPrivateNetwork ||
			!reflect.DeepEqual(cfg.ExternalControllerCors.AllowOrigins, []string{"https://example.invalid"}) {
			t.Fatalf("%s: expected ExternalControllerCors preserved, got %+v", stage, cfg.ExternalControllerCors)
		}
		if cfg.Secret != "placeholder-secret" {
			t.Fatalf("%s: expected Secret preserved, got %q", stage, cfg.Secret)
		}
	}

	assertPreserved("after patchExternalController")

	if err := process(cfg, "/tmp/placeholder-profile"); err != nil {
		t.Fatalf("process returned error: %v", err)
	}
	assertPreserved("after full process")
}

func TestPatchListenersFiltersUnsupportedTypes(t *testing.T) {
	cfg := config.DefaultRawConfig()
	cfg.Listeners = []map[string]any{
		{"name": "tproxy-in", "type": "tproxy", "port": 7894},
		{"name": "redir-in", "type": "redir", "port": 7893},
		{"name": "tun-in", "type": "tun"},
		{"name": "http-in", "type": "http", "port": 8080},
		{"name": "socks-in", "type": "socks", "port": 1080},
		{"name": "mixed-in", "type": "mixed", "port": 7890},
	}

	if err := patchListeners(cfg, ""); err != nil {
		t.Fatalf("patchListeners returned error: %v", err)
	}

	if len(cfg.Listeners) != 3 {
		t.Fatalf("expected 3 supported listeners remaining, got %d (%v)", len(cfg.Listeners), cfg.Listeners)
	}
	wantTypes := []string{"http", "socks", "mixed"}
	for i, want := range wantTypes {
		if got, _ := cfg.Listeners[i]["type"].(string); got != want {
			t.Fatalf("listener[%d]: want type %q, got %q", i, want, got)
		}
	}
}

func TestPatchTunDisablesBuiltInTun(t *testing.T) {
	cfg := config.DefaultRawConfig()
	cfg.Tun.Enable = true
	cfg.Tun.AutoRoute = true
	cfg.Tun.AutoDetectInterface = true

	if err := patchTun(cfg, ""); err != nil {
		t.Fatalf("patchTun returned error: %v", err)
	}

	if cfg.Tun.Enable || cfg.Tun.AutoRoute || cfg.Tun.AutoDetectInterface {
		t.Fatalf("expected built-in TUN disabled, got %+v", cfg.Tun)
	}
}

func TestPatchGeneralPreservesNonLoopbackControllerWithoutSecret(t *testing.T) {
	cfg := config.DefaultRawConfig()
	cfg.Interface = "eth0"
	cfg.RoutingMark = 1234
	cfg.ExternalController = "0.0.0.0:9090"
	cfg.ExternalControllerTLS = "[::]:9443"
	cfg.Secret = ""

	if err := patchGeneral(cfg, "/tmp/placeholder-profile"); err != nil {
		t.Fatalf("patchGeneral returned error: %v", err)
	}

	if cfg.Interface != "" || cfg.RoutingMark != 0 {
		t.Fatalf("expected Interface and RoutingMark cleared, got %q / %d", cfg.Interface, cfg.RoutingMark)
	}
	if cfg.ExternalController != "0.0.0.0:9090" || cfg.ExternalControllerTLS != "[::]:9443" {
		t.Fatalf("expected non-loopback controllers without secret preserved, got %q / %q",
			cfg.ExternalController, cfg.ExternalControllerTLS)
	}
	if cfg.ExternalUI != "/tmp/placeholder-profile/ui" {
		t.Fatalf("expected ExternalUI assigned to profileDir/ui, got %q", cfg.ExternalUI)
	}
}

func TestProcessPreservesOverrideNonLoopbackControllerWithoutSecret(t *testing.T) {
	ClearOverride(OverrideSlotSession)
	defer ClearOverride(OverrideSlotSession)

	WriteOverride(OverrideSlotSession, `{"external-controller":"0.0.0.0:9090","secret":""}`)

	cfg := config.DefaultRawConfig()
	cfg.ExternalController = "127.0.0.1:9999"
	cfg.Proxy = []map[string]any{
		{"name": "placeholder-node", "type": "direct"},
	}

	if err := process(cfg, "/tmp/placeholder-profile"); err != nil {
		t.Fatalf("process returned error: %v", err)
	}

	if cfg.ExternalController != "0.0.0.0:9090" {
		t.Fatalf("expected override non-loopback controller preserved without secret, got %q", cfg.ExternalController)
	}
	if cfg.ExternalUI != "/tmp/placeholder-profile/ui" {
		t.Fatalf("expected ExternalUI assigned to profileDir/ui, got %q", cfg.ExternalUI)
	}
}
