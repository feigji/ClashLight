package config

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strconv"
	"sync"
	"time"

	"github.com/metacubex/mihomo/constant"
	"github.com/metacubex/mihomo/log"
)

var errDuplicateJSONKey = errors.New("duplicate JSON object key")

type OverrideSlot int

const (
	OverrideSlotPersist OverrideSlot = iota
	OverrideSlotSession
)

const defaultPersistOverride = `{}`
const defaultSessionOverride = `{}`

var (
	overrideMu      sync.RWMutex
	sessionOverride = defaultSessionOverride
)

func overridePersistPath() string {
	return constant.Path.Resolve("override.json")
}

func checkField(obj map[string]any, key string, valid func(any) bool) bool {
	v, exists := obj[key]
	if !exists {
		return true
	}
	return valid(v)
}

func isOptionalInt32(v any) bool {
	if v == nil {
		return true
	}
	n, ok := v.(json.Number)
	if !ok {
		return false
	}
	_, err := strconv.ParseInt(string(n), 10, 32)
	return err == nil
}

func isOptionalBool(v any) bool {
	if v == nil {
		return true
	}
	_, ok := v.(bool)
	return ok
}

func isOptionalString(v any) bool {
	if v == nil {
		return true
	}
	_, ok := v.(string)
	return ok
}

func isOptionalEnum(allowed ...string) func(any) bool {
	return func(v any) bool {
		if v == nil {
			return true
		}
		s, ok := v.(string)
		if !ok {
			return false
		}
		for _, a := range allowed {
			if s == a {
				return true
			}
		}
		return false
	}
}

func isOptionalStringList(v any) bool {
	if v == nil {
		return true
	}
	arr, ok := v.([]any)
	if !ok {
		return false
	}
	for _, elem := range arr {
		if _, ok := elem.(string); !ok {
			return false
		}
	}
	return true
}

func isOptionalStringMap(v any) bool {
	if v == nil {
		return true
	}
	m, ok := v.(map[string]any)
	if !ok {
		return false
	}
	for _, val := range m {
		if _, ok := val.(string); !ok {
			return false
		}
	}
	return true
}

func validateNestedObject(obj map[string]any, key string, validator func(map[string]any) bool) bool {
	v, exists := obj[key]
	if !exists {
		return true
	}
	m, ok := v.(map[string]any)
	if !ok || m == nil {
		return false
	}
	return validator(m)
}

func validateExternalControllerCors(m map[string]any) bool {
	return checkField(m, "allow-origins", isOptionalStringList) &&
		checkField(m, "allow-private-network", isOptionalBool)
}

func validateDnsFallbackFilter(m map[string]any) bool {
	return checkField(m, "geoip", isOptionalBool) &&
		checkField(m, "geoip-code", isOptionalString) &&
		checkField(m, "ipcidr", isOptionalStringList) &&
		checkField(m, "domain", isOptionalStringList)
}

func validateDns(m map[string]any) bool {
	return checkField(m, "enable", isOptionalBool) &&
		checkField(m, "prefer-h3", isOptionalBool) &&
		checkField(m, "listen", isOptionalString) &&
		checkField(m, "ipv6", isOptionalBool) &&
		checkField(m, "use-hosts", isOptionalBool) &&
		checkField(m, "enhanced-mode", isOptionalEnum("normal", "redir-host", "fake-ip")) &&
		checkField(m, "nameserver", isOptionalStringList) &&
		checkField(m, "fallback", isOptionalStringList) &&
		checkField(m, "default-nameserver", isOptionalStringList) &&
		checkField(m, "fake-ip-filter", isOptionalStringList) &&
		checkField(m, "fake-ip-filter-mode", isOptionalEnum("blacklist", "whitelist", "rule")) &&
		validateNestedObject(m, "fallback-filter", validateDnsFallbackFilter) &&
		checkField(m, "nameserver-policy", isOptionalStringMap)
}

func validateApp(m map[string]any) bool {
	return checkField(m, "append-system-dns", isOptionalBool)
}

func validateProtocolConfig(m map[string]any) bool {
	return checkField(m, "ports", isOptionalStringList) &&
		checkField(m, "override-destination", isOptionalBool)
}

func validateSniff(m map[string]any) bool {
	return validateNestedObject(m, "HTTP", validateProtocolConfig) &&
		validateNestedObject(m, "TLS", validateProtocolConfig) &&
		validateNestedObject(m, "QUIC", validateProtocolConfig)
}

func validateSniffer(m map[string]any) bool {
	return checkField(m, "enable", isOptionalBool) &&
		validateNestedObject(m, "sniff", validateSniff) &&
		checkField(m, "force-dns-mapping", isOptionalBool) &&
		checkField(m, "parse-pure-ip", isOptionalBool) &&
		checkField(m, "override-destination", isOptionalBool) &&
		checkField(m, "force-domain", isOptionalStringList) &&
		checkField(m, "skip-domain", isOptionalStringList) &&
		checkField(m, "skip-src-address", isOptionalStringList) &&
		checkField(m, "skip-dst-address", isOptionalStringList)
}

func validateGeoXUrl(m map[string]any) bool {
	return checkField(m, "geoip", isOptionalString) &&
		checkField(m, "mmdb", isOptionalString) &&
		checkField(m, "geosite", isOptionalString)
}

// validateConfigurationOverride mirrors Kotlin ConfigurationOverride.serializer()
// (Json { ignoreUnknownKeys = true }) field by field so Go and Kotlin agree on
// whether an existing override.json is corrupted and must be backed up before overwrite.
func validateConfigurationOverride(obj map[string]any) bool {
	return checkField(obj, "port", isOptionalInt32) &&
		checkField(obj, "socks-port", isOptionalInt32) &&
		checkField(obj, "redir-port", isOptionalInt32) &&
		checkField(obj, "tproxy-port", isOptionalInt32) &&
		checkField(obj, "mixed-port", isOptionalInt32) &&
		checkField(obj, "authentication", isOptionalStringList) &&
		checkField(obj, "allow-lan", isOptionalBool) &&
		checkField(obj, "bind-address", isOptionalString) &&
		checkField(obj, "mode", isOptionalEnum("direct", "global", "rule", "script")) &&
		checkField(obj, "log-level", isOptionalEnum("debug", "info", "warning", "error", "silent", "unknown")) &&
		checkField(obj, "ipv6", isOptionalBool) &&
		checkField(obj, "external-controller", isOptionalString) &&
		checkField(obj, "external-controller-tls", isOptionalString) &&
		validateNestedObject(obj, "external-controller-cors", validateExternalControllerCors) &&
		checkField(obj, "secret", isOptionalString) &&
		checkField(obj, "hosts", isOptionalStringMap) &&
		checkField(obj, "unified-delay", isOptionalBool) &&
		checkField(obj, "geodata-mode", isOptionalBool) &&
		checkField(obj, "tcp-concurrent", isOptionalBool) &&
		checkField(obj, "find-process-mode", isOptionalEnum("off", "strict", "always")) &&
		validateNestedObject(obj, "dns", validateDns) &&
		validateNestedObject(obj, "clash-for-android", validateApp) &&
		validateNestedObject(obj, "sniffer", validateSniffer) &&
		validateNestedObject(obj, "geox-url", validateGeoXUrl)
}

func decodeStrictJSONValue(dec *json.Decoder) (any, error) {
	tok, err := dec.Token()
	if err != nil {
		return nil, err
	}
	delim, isDelim := tok.(json.Delim)
	if !isDelim {
		return tok, nil
	}
	switch delim {
	case '{':
		obj := make(map[string]any)
		for dec.More() {
			keyTok, err := dec.Token()
			if err != nil {
				return nil, err
			}
			key, ok := keyTok.(string)
			if !ok {
				return nil, fmt.Errorf("expected string key, got %T", keyTok)
			}
			if _, exists := obj[key]; exists {
				return nil, errDuplicateJSONKey
			}
			val, err := decodeStrictJSONValue(dec)
			if err != nil {
				return nil, err
			}
			obj[key] = val
		}
		endTok, err := dec.Token()
		if err != nil {
			return nil, err
		}
		if endTok != json.Delim('}') {
			return nil, fmt.Errorf("expected closing '}', got %v", endTok)
		}
		return obj, nil
	case '[':
		arr := make([]any, 0)
		for dec.More() {
			val, err := decodeStrictJSONValue(dec)
			if err != nil {
				return nil, err
			}
			arr = append(arr, val)
		}
		endTok, err := dec.Token()
		if err != nil {
			return nil, err
		}
		if endTok != json.Delim(']') {
			return nil, fmt.Errorf("expected closing ']', got %v", endTok)
		}
		return arr, nil
	default:
		return nil, fmt.Errorf("unexpected delimiter %q", delim)
	}
}

func isValidOverrideJSON(data []byte) bool {
	trimmed := bytes.TrimSpace(data)
	if len(trimmed) == 0 {
		return false
	}
	dec := json.NewDecoder(bytes.NewReader(trimmed))
	dec.UseNumber()
	val, err := decodeStrictJSONValue(dec)
	if err != nil {
		return false
	}
	obj, ok := val.(map[string]any)
	if !ok || obj == nil {
		return false
	}
	if _, err := dec.Token(); err != io.EOF {
		return false
	}
	return validateConfigurationOverride(obj)
}

func writeFileWithLimit(targetPath string, reader io.Reader, maxBytes int64, perm os.FileMode) error {
	dir := filepath.Dir(targetPath)
	if err := os.MkdirAll(dir, 0700); err != nil {
		return err
	}

	tmp, err := os.CreateTemp(dir, ".atomic-*.tmp")
	if err != nil {
		return err
	}
	tmpPath := tmp.Name()
	cleanup := true
	defer func() {
		if cleanup {
			_ = os.Remove(tmpPath)
		}
	}()

	if err := tmp.Chmod(perm); err != nil {
		_ = tmp.Close()
		return err
	}

	src := reader
	if maxBytes > 0 {
		src = io.LimitReader(reader, maxBytes+1)
	}

	written, err := io.Copy(tmp, src)
	if err != nil {
		_ = tmp.Close()
		return err
	}
	if maxBytes > 0 && written > maxBytes {
		_ = tmp.Close()
		return fmt.Errorf("download exceeds maximum size limit (%d MB)", maxBytes/(1024*1024))
	}
	if err := tmp.Sync(); err != nil {
		_ = tmp.Close()
		return err
	}
	if err := tmp.Close(); err != nil {
		return err
	}
	if err := os.Rename(tmpPath, targetPath); err != nil {
		return err
	}
	cleanup = false
	return nil
}

func writeFileAtomic(targetPath string, data []byte, perm os.FileMode) error {
	return writeFileWithLimit(targetPath, bytes.NewReader(data), 0, perm)
}

func backupCorruptOverrideIfNeeded(path string) (string, error) {
	existing, err := os.ReadFile(path)
	if err != nil {
		if os.IsNotExist(err) {
			return "", nil
		}
		return "", err
	}
	if isValidOverrideJSON(existing) {
		return "", nil
	}

	dir := filepath.Dir(path)
	stamp := time.Now().Format("20060102-150405")
	backupPath := filepath.Join(dir, fmt.Sprintf("override.json.corrupt-%s.bak", stamp))
	for i := 1; i <= 100; i++ {
		if _, statErr := os.Stat(backupPath); os.IsNotExist(statErr) {
			break
		}
		backupPath = filepath.Join(dir, fmt.Sprintf("override.json.corrupt-%s-%d.bak", stamp, i))
	}

	if err := writeFileAtomic(backupPath, existing, 0600); err != nil {
		return "", err
	}
	log.Warnln("Backed up corrupted override.json to %s", filepath.Base(backupPath))
	return backupPath, nil
}

func ReadOverride(slot OverrideSlot) string {
	switch slot {
	case OverrideSlotPersist:
		overrideMu.RLock()
		defer overrideMu.RUnlock()

		file, err := os.OpenFile(overridePersistPath(), os.O_RDONLY, 0600)
		if err != nil {
			if os.IsNotExist(err) {
				return defaultPersistOverride
			}
			log.Warnln("Read persist override failed: %s", err.Error())
			return ""
		}
		defer file.Close()

		buf, err := io.ReadAll(file)
		if err != nil {
			log.Warnln("Read persist override content failed: %s", err.Error())
			return ""
		}

		return string(buf)
	case OverrideSlotSession:
		overrideMu.RLock()
		defer overrideMu.RUnlock()
		return sessionOverride
	}

	return ""
}

func WriteOverride(slot OverrideSlot, content string) {
	switch slot {
	case OverrideSlotPersist:
		overrideMu.Lock()
		defer overrideMu.Unlock()

		path := overridePersistPath()
		if _, err := backupCorruptOverrideIfNeeded(path); err != nil {
			log.Errorln("Backup corrupted persist override failed, aborting write: %s", err.Error())
			return
		}
		if err := writeFileAtomic(path, []byte(content), 0600); err != nil {
			log.Errorln("Write persist override atomically failed: %s", err.Error())
		}
	case OverrideSlotSession:
		overrideMu.Lock()
		defer overrideMu.Unlock()
		sessionOverride = content
	}
}

func ClearOverride(slot OverrideSlot) {
	switch slot {
	case OverrideSlotPersist:
		overrideMu.Lock()
		defer overrideMu.Unlock()
		_ = os.Remove(overridePersistPath())
	case OverrideSlotSession:
		overrideMu.Lock()
		defer overrideMu.Unlock()
		sessionOverride = defaultSessionOverride
	}
}
