package config

import (
	"encoding/json"
	"errors"
	"fmt"
	"net"
	"net/netip"
	"strings"

	"github.com/dlclark/regexp2"

	"cfa/native/common"

	"github.com/metacubex/mihomo/common/utils"
	"github.com/metacubex/mihomo/config"
	C "github.com/metacubex/mihomo/constant"
	"github.com/metacubex/mihomo/log"
)

var processors = []processor{
	patchExternalController, // must before patchOverride, so we only apply ExternalController in Override settings
	patchInbound,            // must before patchOverride, so subscription inbound/controller/secret/dns.listen are stripped unless set in Override
	patchOverride,
	patchGeneral,
	patchProfile,
	patchDns,
	patchTun,
	patchListeners,
	patchProviders,
	patchGlobalGroup,
	validConfig,
}

type processor func(cfg *config.RawConfig, profileDir string) error

func patchOverride(cfg *config.RawConfig, _ string) error {
	if err := json.NewDecoder(strings.NewReader(ReadOverride(OverrideSlotPersist))).Decode(cfg); err != nil {
		log.Warnln("Apply persist override: %s", err.Error())
	}
	if err := json.NewDecoder(strings.NewReader(ReadOverride(OverrideSlotSession))).Decode(cfg); err != nil {
		log.Warnln("Apply session override: %s", err.Error())
	}

	return nil
}

func patchExternalController(cfg *config.RawConfig, _ string) error {
	defaults := config.DefaultRawConfig()
	cfg.ExternalController = ""
	cfg.ExternalControllerTLS = ""
	cfg.ExternalDohServer = ""
	cfg.ExternalUI = ""
	cfg.ExternalUIURL = ""
	cfg.ExternalUIName = ""
	// Reset to mihomo default (AllowOrigins=["*"], AllowPrivateNetwork=true) so
	// subscription CORS rules are stripped without breaking web UI private-network access.
	cfg.ExternalControllerCors = defaults.ExternalControllerCors

	return nil
}

func patchInbound(cfg *config.RawConfig, _ string) error {
	defaults := config.DefaultRawConfig()
	cfg.AllowLan = false
	cfg.BindAddress = defaults.BindAddress
	cfg.MixedPort = 0
	cfg.Port = 0
	cfg.SocksPort = 0
	cfg.RedirPort = 0
	cfg.TProxyPort = 0
	cfg.ShadowSocksConfig = ""
	cfg.VmessConfig = ""
	cfg.Tunnels = nil
	cfg.TuicServer = config.RawTuicServer{}
	cfg.DNS.Listen = ""
	cfg.ExternalControllerUnix = ""
	cfg.ExternalControllerPipe = ""
	cfg.Secret = ""
	cfg.Authentication = []string{}
	cfg.SkipAuthPrefixes = nil
	// CRITICAL: Never set LanAllowedIPs to nil/empty!
	// In mihomo adapter/inbound/ipfilter.go, IsRemoteAddrDisAllowed() returns
	// isAllowed(ip) && !isDisAllowed(ip), where prefixesContains(nil, ip) is ALWAYS false.
	// Setting nil causes default HTTP/SOCKS/Mixed listeners (including Android VPN's local
	// system HTTP proxy 127.x.y.z:port started by TunService.listenHttp) to immediately
	// close every incoming TCP connection. Reset to DefaultRawConfig().LanAllowedIPs
	// ([0.0.0.0/0, ::/0]) to strip subscription restrictions while keeping loopback & LAN working.
	cfg.LanAllowedIPs = defaults.LanAllowedIPs
	cfg.LanDisAllowedIPs = nil
	cfg.Listeners = nil

	return nil
}

func isLoopbackControllerAddr(raw string) bool {
	s := strings.TrimSpace(raw)
	if s == "" {
		return true
	}
	if idx := strings.Index(s, "://"); idx >= 0 {
		s = s[idx+3:]
	}
	if idx := strings.IndexByte(s, '/'); idx >= 0 {
		s = s[:idx]
	}
	if s == "" || strings.HasPrefix(s, ":") {
		return false
	}
	host := s
	if strings.HasPrefix(s, "[") {
		if h, _, err := net.SplitHostPort(s); err == nil {
			host = h
		} else if closeIdx := strings.IndexByte(s, ']'); closeIdx > 1 {
			host = s[1:closeIdx]
		} else {
			return false
		}
	} else if h, _, err := net.SplitHostPort(s); err == nil {
		host = h
	}
	host = strings.TrimSpace(strings.ToLower(host))
	if host == "" {
		return false
	}
	if host == "localhost" || host == "localhost." {
		return true
	}
	if z := strings.IndexByte(host, '%'); z >= 0 {
		host = host[:z]
	}
	addr, err := netip.ParseAddr(host)
	if err != nil {
		return false
	}
	return addr.Unmap().IsLoopback()
}

func patchGeneral(cfg *config.RawConfig, profileDir string) error {
	cfg.Interface = ""
	cfg.RoutingMark = 0
	if strings.TrimSpace(cfg.Secret) == "" {
		if cfg.ExternalController != "" && !isLoopbackControllerAddr(cfg.ExternalController) {
			log.Warnln("Cleared non-loopback external-controller without secret")
			cfg.ExternalController = ""
		}
		if cfg.ExternalControllerTLS != "" && !isLoopbackControllerAddr(cfg.ExternalControllerTLS) {
			log.Warnln("Cleared non-loopback external-controller-tls without secret")
			cfg.ExternalControllerTLS = ""
		}
	}
	if cfg.ExternalController != "" || cfg.ExternalControllerTLS != "" {
		cfg.ExternalUI = profileDir + "/ui"
	}

	return nil
}

func patchProfile(cfg *config.RawConfig, _ string) error {
	cfg.Profile.StoreSelected = false
	cfg.Profile.StoreFakeIP = true

	return nil
}

func patchDns(cfg *config.RawConfig, _ string) error {
	if !cfg.DNS.Enable {
		cfg.DNS = config.DefaultRawConfig().DNS
		cfg.DNS.Enable = true
		cfg.DNS.Listen = ""
		cfg.DNS.NameServer = defaultNameServers
		cfg.DNS.EnhancedMode = C.DNSFakeIP
		cfg.DNS.FakeIPRange = defaultFakeIPRange
		cfg.DNS.FakeIPFilter = defaultFakeIPFilter

		cfg.ClashForAndroid.AppendSystemDNS = true
	}

	if cfg.ClashForAndroid.AppendSystemDNS {
		cfg.DNS.NameServer = append(cfg.DNS.NameServer, "system://")
	}

	return nil
}

func patchTun(cfg *config.RawConfig, _ string) error {
	cfg.Tun.Enable = false
	cfg.Tun.AutoRoute = false
	cfg.Tun.AutoDetectInterface = false
	return nil
}

func patchListeners(cfg *config.RawConfig, _ string) error {
	newListeners := make([]map[string]any, 0, len(cfg.Listeners))
	for _, mapping := range cfg.Listeners {
		if proxyType, existType := mapping["type"].(string); existType {
			switch proxyType {
			case "tproxy", "redir", "tun":
				continue // remove those listeners which is not supported
			}
		}
		newListeners = append(newListeners, mapping)
	}
	cfg.Listeners = newListeners
	return nil
}

func patchProviders(cfg *config.RawConfig, profileDir string) error {
	forEachProviders(cfg, func(index int, total int, key string, provider map[string]any, prefix string) {
		path, _ := provider["path"].(string)
		if len(path) > 0 {
			path = common.ResolveAsRoot(path)
		} else if url, ok := provider["url"].(string); ok {
			path = prefix + "/" + utils.MakeHash([]byte(url)).String() // same as C.GetPathByHash
		} else {
			return // both path and url are empty, maybe inline provider
		}
		provider["path"] = profileDir + "/providers/" + path
	})

	return nil
}

func extractStringList(raw any) []string {
	switch v := raw.(type) {
	case []string:
		out := make([]string, 0, len(v))
		for _, s := range v {
			if s != "" {
				out = append(out, s)
			}
		}
		return out
	case []any:
		out := make([]string, 0, len(v))
		for _, item := range v {
			if s, ok := item.(string); ok && s != "" {
				out = append(out, s)
			}
		}
		return out
	default:
		return nil
	}
}

func patchGlobalGroup(cfg *config.RawConfig, _ string) error {
	globalIdx := -1
	for idx, mapping := range cfg.ProxyGroup {
		if name, ok := mapping["name"].(string); ok && name == "GLOBAL" {
			globalIdx = idx
			break
		}
	}
	if globalIdx < 0 {
		// Mihomo config.go:981-993 auto-generates GLOBAL Selector with DIRECT, REJECT, all proxies, and all proxy-groups.
		return nil
	}

	globalMap := cfg.ProxyGroup[globalIdx]
	groupType, _ := globalMap["type"].(string)
	if groupType != "" && !strings.EqualFold(groupType, "select") {
		return nil
	}

	// Detect any group that directly or transitively references GLOBAL to avoid DAG cycles.
	deps := make(map[string][]string, len(cfg.ProxyGroup))
	for _, mapping := range cfg.ProxyGroup {
		name, _ := mapping["name"].(string)
		if name == "" || name == "GLOBAL" {
			continue
		}
		deps[name] = extractStringList(mapping["proxies"])
	}
	var refsGlobal func(name string, visiting map[string]bool) bool
	refsGlobal = func(name string, visiting map[string]bool) bool {
		if name == "GLOBAL" {
			return true
		}
		if visiting[name] {
			return false
		}
		visiting[name] = true
		for _, d := range deps[name] {
			if refsGlobal(d, visiting) {
				return true
			}
		}
		return false
	}

	existing := extractStringList(globalMap["proxies"])
	seen := make(map[string]struct{}, len(existing)+len(cfg.ProxyGroup)+2)
	merged := make([]any, 0, len(existing)+len(cfg.ProxyGroup)+2)
	appendUnique := func(name string) {
		if name == "" || name == "GLOBAL" {
			return
		}
		if _, ok := seen[name]; ok {
			return
		}
		seen[name] = struct{}{}
		merged = append(merged, name)
	}

	// Ensure all non-hidden user proxy groups and DIRECT are available in explicit GLOBAL selector.
	for _, mapping := range cfg.ProxyGroup {
		name, _ := mapping["name"].(string)
		if name == "" || name == "GLOBAL" {
			continue
		}
		if hidden, _ := mapping["hidden"].(bool); hidden {
			continue
		}
		if refsGlobal(name, map[string]bool{}) {
			continue
		}
		appendUnique(name)
	}
	appendUnique("DIRECT")
	for _, name := range existing {
		appendUnique(name)
	}

	globalMap["proxies"] = merged
	return nil
}

func validConfig(cfg *config.RawConfig, _ string) error {
	if len(cfg.Proxy) == 0 && len(cfg.ProxyProvider) == 0 {
		return errors.New("profile does not contain `proxies` or `proxy-providers`")
	}

	if _, err := regexp2.Compile(cfg.ClashForAndroid.UiSubtitlePattern, 0); err != nil {
		return fmt.Errorf("compile ui-subtitle-pattern: %s", err.Error())
	}

	return nil
}

func process(cfg *config.RawConfig, profileDir string) error {
	for _, p := range processors {
		if err := p(cfg, profileDir); err != nil {
			return err
		}
	}

	return nil
}
