package config

import (
	"encoding/base64"
	"testing"
)

func TestParseProfileTitle(t *testing.T) {
	encodedCN := base64.StdEncoding.EncodeToString([]byte("测试订阅-A"))
	encodedRaw := base64.RawStdEncoding.EncodeToString([]byte("云端线路"))
	encodedURL := base64.URLEncoding.EncodeToString([]byte("Demo+Sub/1"))

	cases := []struct {
		name   string
		header string
		want   string
	}{
		{"prefixed_base64_cn", "base64:" + encodedCN, "测试订阅-A"},
		{"uppercase_prefix_raw_base64", "BASE64: " + encodedRaw, "云端线路"},
		{"prefixed_urlsafe_base64", "base64:" + encodedURL, "Demo+Sub/1"},
		{"unprefixed_base64_cn", encodedCN, "测试订阅-A"},
		{"plain_ascii", "ExampleSub", "ExampleSub"},
		{"plain_utf8", "演示线路", "演示线路"},
		{"percent_encoded", "%E6%BC%94%E7%A4%BA%E8%AE%A2%E9%98%85", "演示订阅"},
		{"invalid_prefixed_base64", "base64:!!!invalid!!!", ""},
		{"empty", "   ", ""},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if got := parseProfileTitle(tc.header); got != tc.want {
				t.Fatalf("parseProfileTitle(%q) = %q, want %q", tc.header, got, tc.want)
			}
		})
	}
}

func TestParseContentDispositionFilename(t *testing.T) {
	cases := []struct {
		name   string
		header string
		want   string
	}{
		{"rfc5987_utf8_yaml", `attachment; filename="fallback.yaml"; filename*=UTF-8''%E7%A4%BA%E4%BE%8B%E8%AE%A2%E9%98%85.yaml`, "示例订阅"},
		{"quoted_yml", `attachment; filename="DemoPanel.yml"`, "DemoPanel"},
		{"percent_filename", `attachment; filename="%E6%B5%8B%E8%AF%95%20Sub.yaml"`, "测试 Sub"},
		{"no_ext", `inline; filename="MockNode"`, "MockNode"},
		{"empty", "", ""},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if got := parseContentDispositionFilename(tc.header); got != tc.want {
				t.Fatalf("parseContentDispositionFilename(%q) = %q, want %q", tc.header, got, tc.want)
			}
		})
	}
}

func TestResolveSubscriptionTitlePriority(t *testing.T) {
	if got := resolveSubscriptionTitle(
		"base64:"+base64.StdEncoding.EncodeToString([]byte("演示机场")),
		`attachment; filename="Fallback.yaml"`,
	); got != "演示机场" {
		t.Fatalf("expected profile-title priority, got %q", got)
	}

	if got := resolveSubscriptionTitle(
		"",
		`attachment; filename*=UTF-8''Mock%20Profile.yaml`,
	); got != "Mock Profile" {
		t.Fatalf("expected content-disposition fallback, got %q", got)
	}

	if got := resolveSubscriptionTitle(
		"base64:!!!invalid!!!",
		`attachment; filename="Backup.yml"`,
	); got != "Backup" {
		t.Fatalf("expected fallback on invalid base64 profile-title, got %q", got)
	}
}
