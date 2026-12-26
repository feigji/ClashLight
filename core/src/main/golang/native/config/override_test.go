package config

import (
	"bytes"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"testing"

	"github.com/metacubex/mihomo/constant"
)

func TestOverrideAtomicWriteAndCorruptBackup(t *testing.T) {
	home := t.TempDir()
	constant.SetHomeDir(home)

	// Missing file returns default empty JSON object
	if got := ReadOverride(OverrideSlotPersist); got != `{}` {
		t.Fatalf("missing file: expected {}, got %q", got)
	}

	// Normal atomic write
	WriteOverride(OverrideSlotPersist, `{"ipv6":false}`)
	if got := ReadOverride(OverrideSlotPersist); got != `{"ipv6":false}` {
		t.Fatalf("after normal write: got %q", got)
	}

	// No stray temp files left behind
	entries, err := os.ReadDir(home)
	if err != nil {
		t.Fatalf("read home dir: %v", err)
	}
	for _, e := range entries {
		if strings.HasSuffix(e.Name(), ".tmp") {
			t.Fatalf("unexpected temp file left behind: %s", e.Name())
		}
	}

	// Simulate corrupted override.json on disk
	corruptContent := `{"ipv6": true, BROKEN`
	overridePath := filepath.Join(home, "override.json")
	if err := os.WriteFile(overridePath, []byte(corruptContent), 0600); err != nil {
		t.Fatalf("write corrupt override: %v", err)
	}

	// ReadOverride must return raw corrupt string (never silently mask with {})
	if got := ReadOverride(OverrideSlotPersist); got != corruptContent {
		t.Fatalf("corrupt read: expected raw corrupt content, got %q", got)
	}

	// Writing a new valid override must back up the corrupted original first
	WriteOverride(OverrideSlotPersist, `{"mode":"rule"}`)
	if got := ReadOverride(OverrideSlotPersist); got != `{"mode":"rule"}` {
		t.Fatalf("after overwrite of corrupt file: got %q", got)
	}

	backups, err := filepath.Glob(filepath.Join(home, "override.json.corrupt-*.bak"))
	if err != nil {
		t.Fatalf("glob backups: %v", err)
	}
	if len(backups) != 1 {
		t.Fatalf("expected 1 corrupt backup file, got %d (%v)", len(backups), backups)
	}
	bakData, err := os.ReadFile(backups[0])
	if err != nil {
		t.Fatalf("read backup: %v", err)
	}
	if string(bakData) != corruptContent {
		t.Fatalf("backup content mismatch: expected %q, got %q", corruptContent, string(bakData))
	}
}

func TestIsValidOverrideJSON(t *testing.T) {
	valid := []string{
		`{}`,
		`{"ipv6":true}`,
		"  {\"mode\":\"global\"}\n",
		// Unknown keys must remain valid (matches Kotlin Json { ignoreUnknownKeys = true })
		`{"unknown-future-key":123,"ipv6":false,"dns":{"enable":true,"extra":"ok"}}`,
		// Strings containing braces/escapes and arrays of distinct objects sharing a key name
		`{"secret":"a{b}\"c\\}","unknown":[{"k":1},{"k":2}]}`,
		// Nullable fields explicitly null
		`{"port":null,"ipv6":null,"mode":null,"hosts":null,"authentication":null,"dns":{"enable":null,"nameserver":null,"enhanced-mode":null}}`,
		// Full valid schema covering ints, bools, strings, lists, maps, nested objects, enums
		`{"port":7890,"socks-port":7891,"redir-port":7892,"tproxy-port":7893,"mixed-port":7894,` +
			`"authentication":["user:pass"],"allow-lan":true,"bind-address":"*","mode":"rule",` +
			`"log-level":"warning","ipv6":false,"external-controller":"127.0.0.1:9090",` +
			`"external-controller-tls":"127.0.0.1:9443","external-controller-cors":{"allow-origins":["*"],"allow-private-network":true},` +
			`"secret":"placeholder-secret","hosts":{"example.invalid":"127.0.0.1"},` +
			`"unified-delay":true,"geodata-mode":true,"tcp-concurrent":true,"find-process-mode":"strict",` +
			`"dns":{"enable":true,"prefer-h3":false,"listen":"0.0.0.0:1053","ipv6":false,"use-hosts":true,` +
			`"enhanced-mode":"fake-ip","nameserver":["1.1.1.1"],"fallback":["8.8.8.8"],` +
			`"default-nameserver":["223.5.5.5"],"fake-ip-filter":["*.lan"],"fake-ip-filter-mode":"blacklist",` +
			`"fallback-filter":{"geoip":true,"geoip-code":"CN","ipcidr":["240.0.0.0/4"],"domain":["+.example.invalid"]},` +
			`"nameserver-policy":{"+.example.invalid":"1.1.1.1"}},` +
			`"clash-for-android":{"append-system-dns":true},` +
			`"sniffer":{"enable":true,"sniff":{"HTTP":{"ports":["80"],"override-destination":true},` +
			`"TLS":{"ports":["443"]},"QUIC":{"ports":["443"],"override-destination":false}},` +
			`"force-dns-mapping":true,"parse-pure-ip":true,"override-destination":false,` +
			`"force-domain":["+.example.invalid"],"skip-domain":["Mijia Cloud"],` +
			`"skip-src-address":["192.168.0.0/16"],"skip-dst-address":["10.0.0.0/8"]},` +
			`"geox-url":{"geoip":"https://example.invalid/geoip","mmdb":"https://example.invalid/mmdb","geosite":"https://example.invalid/geosite"}}`,
	}
	for _, s := range valid {
		if !isValidOverrideJSON([]byte(s)) {
			t.Fatalf("expected valid override JSON: %q", s)
		}
	}

	invalid := []string{
		"",
		"   ",
		"null",
		"[]",
		`"str"`,
		"123",
		`{"a":1} trailing`,
		`{broken`,
		// Known field type mismatches
		`{"ipv6":"bad"}`,
		`{"port":"7890"}`,
		`{"port":7890.5}`,
		`{"port":9999999999999}`,
		`{"allow-lan":1}`,
		`{"bind-address":123}`,
		`{"authentication":"user:pass"}`,
		`{"authentication":[123]}`,
		`{"hosts":["127.0.0.1"]}`,
		`{"hosts":{"example.invalid":123}}`,
		`{"dns":{"nameserver-policy":{"a":true}}}`,
		`{"sniffer":{"sniff":{"HTTP":{"ports":[80]}}}}`,
		// Invalid enum values
		`{"mode":"invalid-mode"}`,
		`{"log-level":"verbose"}`,
		`{"find-process-mode":"auto"}`,
		`{"dns":{"enhanced-mode":"invalid"}}`,
		`{"dns":{"fake-ip-filter-mode":"deny"}}`,
		// Non-nullable nested objects set to null or scalar/array
		`{"dns":null}`,
		`{"dns":"bad"}`,
		`{"dns":{"fallback-filter":null}}`,
		`{"dns":{"fallback-filter":[]}}`,
		`{"clash-for-android":null}`,
		`{"clash-for-android":true}`,
		`{"sniffer":null}`,
		`{"sniffer":{"sniff":null}}`,
		`{"sniffer":{"sniff":{"HTTP":null}}}`,
		`{"sniffer":{"sniff":{"TLS":"bad"}}}`,
		`{"sniffer":{"sniff":{"QUIC":123}}}`,
		`{"geox-url":null}`,
		`{"external-controller-cors":null}`,
		// Duplicate keys at top level, nested known objects, unknown objects, arrays, and escaped keys
		`{"ipv6":"bad","ipv6":true}`,
		`{"dns":null,"dns":{}}`,
		`{"mode":"invalid","mode":"rule"}`,
		`{"port":"bad","port":7890}`,
		`{"dns":{"enable":"bad","enable":true}}`,
		`{"sniffer":{"sniff":{"HTTP":{"ports":"bad","ports":["80"]}}}}`,
		`{"unknown":{"a":1,"a":2}}`,
		`{"unknown":[{"a":1,"a":2}]}`,
		`{"ipv6":"bad","\u0069pv6":true}`,
		// Trailing commas / malformed tokens
		`{"ipv6":true,}`,
		`{"ipv6":true} {}`,
	}
	for _, s := range invalid {
		if isValidOverrideJSON([]byte(s)) {
			t.Fatalf("expected invalid override JSON: %q", s)
		}
	}
}

func TestStructurallyCorruptOverrideTriggersBackupAndValidUnknownKeysDoNot(t *testing.T) {
	cases := []struct {
		name    string
		content string
	}{
		{name: "type_mismatch", content: `{"ipv6":"bad"}`},
		{name: "invalid_enum", content: `{"mode":"not-a-mode"}`},
		{name: "nested_object_null", content: `{"dns":null}`},
		{name: "nested_object_scalar", content: `{"sniffer":{"sniff":{"HTTP":"bad"}}}`},
		{name: "duplicate_key_ipv6", content: `{"ipv6":"bad","ipv6":true}`},
		{name: "duplicate_key_dns", content: `{"dns":null,"dns":{}}`},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			home := t.TempDir()
			constant.SetHomeDir(home)

			overridePath := filepath.Join(home, "override.json")
			if err := os.WriteFile(overridePath, []byte(tc.content), 0600); err != nil {
				t.Fatalf("seed corrupt override: %v", err)
			}

			WriteOverride(OverrideSlotPersist, `{"ipv6":false}`)
			if got := ReadOverride(OverrideSlotPersist); got != `{"ipv6":false}` {
				t.Fatalf("expected new override persisted, got %q", got)
			}

			backups, err := filepath.Glob(filepath.Join(home, "override.json.corrupt-*.bak"))
			if err != nil {
				t.Fatalf("glob backups: %v", err)
			}
			if len(backups) != 1 {
				t.Fatalf("expected 1 corrupt backup for %s, got %d (%v)", tc.name, len(backups), backups)
			}
			bakData, err := os.ReadFile(backups[0])
			if err != nil {
				t.Fatalf("read backup: %v", err)
			}
			if string(bakData) != tc.content {
				t.Fatalf("backup content mismatch: expected %q, got %q", tc.content, string(bakData))
			}
		})
	}

	// Valid override with unknown keys must NOT generate a corrupt backup
	home := t.TempDir()
	constant.SetHomeDir(home)
	overridePath := filepath.Join(home, "override.json")
	validWithUnknown := `{"unknown-key":"placeholder","ipv6":true}`
	if err := os.WriteFile(overridePath, []byte(validWithUnknown), 0600); err != nil {
		t.Fatalf("seed valid override with unknown keys: %v", err)
	}
	WriteOverride(OverrideSlotPersist, `{"ipv6":false}`)
	backups, err := filepath.Glob(filepath.Join(home, "override.json.corrupt-*.bak"))
	if err != nil {
		t.Fatalf("glob backups: %v", err)
	}
	if len(backups) != 0 {
		t.Fatalf("expected 0 backups for valid override with unknown keys, got %d (%v)", len(backups), backups)
	}
}

type failingReader struct {
	prefix []byte
	sent   bool
}

func (r *failingReader) Read(p []byte) (int, error) {
	if !r.sent {
		r.sent = true
		n := copy(p, r.prefix)
		return n, nil
	}
	return 0, errors.New("simulated stream failure")
}

func TestWriteFileWithLimitAtomicPreservesOriginal(t *testing.T) {
	dir := t.TempDir()
	target := filepath.Join(dir, "config.yaml")
	original := "proxies: []\n"
	if err := os.WriteFile(target, []byte(original), 0600); err != nil {
		t.Fatalf("seed original: %v", err)
	}

	// Exceeding limit fails and leaves original intact + no temp files
	tooBig := bytes.Repeat([]byte("a"), 1025)
	if err := writeFileWithLimit(target, bytes.NewReader(tooBig), 1024, 0600); err == nil {
		t.Fatalf("expected size limit error, got nil")
	}
	got, err := os.ReadFile(target)
	if err != nil || string(got) != original {
		t.Fatalf("original corrupted after oversize write: err=%v got=%q", err, string(got))
	}

	// Mid-stream read error fails and leaves original intact
	if err := writeFileWithLimit(target, &failingReader{prefix: []byte("partial")}, 1024, 0600); err == nil {
		t.Fatalf("expected read error, got nil")
	}
	got, err = os.ReadFile(target)
	if err != nil || string(got) != original {
		t.Fatalf("original corrupted after failed read: err=%v got=%q", err, string(got))
	}

	// Exact limit succeeds atomically
	exact := bytes.Repeat([]byte("b"), 1024)
	if err := writeFileWithLimit(target, bytes.NewReader(exact), 1024, 0600); err != nil {
		t.Fatalf("expected exact-limit write to succeed, got: %v", err)
	}
	got, err = os.ReadFile(target)
	if err != nil || !bytes.Equal(got, exact) {
		t.Fatalf("unexpected content after valid write")
	}

	entries, err := os.ReadDir(dir)
	if err != nil {
		t.Fatalf("read dir: %v", err)
	}
	for _, e := range entries {
		if strings.HasSuffix(e.Name(), ".tmp") {
			t.Fatalf("leftover temp file: %s", e.Name())
		}
	}
}
