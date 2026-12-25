package config

import (
	"encoding/base64"
	U "net/url"
	"strings"
	"unicode"
	"unicode/utf8"
)

func sanitizeProfileName(raw string, stripYamlExt bool) string {
	var b strings.Builder
	for _, r := range strings.TrimSpace(raw) {
		if unicode.IsControl(r) {
			continue
		}
		b.WriteRune(r)
	}
	name := strings.TrimSpace(b.String())
	if name == "" {
		return ""
	}
	if stripYamlExt {
		lower := strings.ToLower(name)
		switch {
		case strings.HasSuffix(lower, ".yaml"):
			name = strings.TrimSpace(name[:len(name)-5])
		case strings.HasSuffix(lower, ".yml"):
			name = strings.TrimSpace(name[:len(name)-4])
		}
	}
	runes := []rune(name)
	if len(runes) > 80 {
		name = strings.TrimSpace(string(runes[:80]))
	}
	return name
}

func decodeBase64UTF8(payload string) (string, bool) {
	cleaned := strings.TrimSpace(payload)
	if cleaned == "" {
		return "", false
	}
	encodings := []*base64.Encoding{
		base64.StdEncoding,
		base64.RawStdEncoding,
		base64.URLEncoding,
		base64.RawURLEncoding,
	}
	for _, enc := range encodings {
		decoded, err := enc.DecodeString(cleaned)
		if err == nil && len(decoded) > 0 && utf8.Valid(decoded) {
			return string(decoded), true
		}
	}
	return "", false
}

func isPrintableUTF8(s string) bool {
	if s == "" || !utf8.ValidString(s) {
		return false
	}
	for _, r := range s {
		if !unicode.IsPrint(r) {
			return false
		}
	}
	return true
}

func hasNonASCII(s string) bool {
	for _, r := range s {
		if r > 0x7F {
			return true
		}
	}
	return false
}

func looksLikeBase64(s string) bool {
	if len(s) < 4 {
		return false
	}
	for _, r := range s {
		if !((r >= 'A' && r <= 'Z') || (r >= 'a' && r <= 'z') || (r >= '0' && r <= '9') ||
			r == '+' || r == '/' || r == '=' || r == '-' || r == '_') {
			return false
		}
	}
	return true
}

func parseProfileTitle(header string) string {
	trimmed := strings.TrimSpace(header)
	if trimmed == "" {
		return ""
	}
	if len(trimmed) >= 7 && strings.EqualFold(trimmed[:7], "base64:") {
		if decoded, ok := decodeBase64UTF8(trimmed[7:]); ok {
			return sanitizeProfileName(decoded, false)
		}
		return ""
	}
	if strings.Contains(trimmed, "%") {
		if unescaped, err := U.PathUnescape(trimmed); err == nil && utf8.ValidString(unescaped) {
			return sanitizeProfileName(unescaped, false)
		}
	}
	if looksLikeBase64(trimmed) {
		if decoded, ok := decodeBase64UTF8(trimmed); ok && isPrintableUTF8(decoded) &&
			(hasNonASCII(decoded) || strings.HasSuffix(trimmed, "=")) {
			return sanitizeProfileName(decoded, false)
		}
	}
	return sanitizeProfileName(trimmed, false)
}

func parseContentDispositionFilename(header string) string {
	if strings.TrimSpace(header) == "" {
		return ""
	}
	candidate := ""
	for _, part := range strings.Split(header, ";") {
		piece := strings.TrimSpace(part)
		lower := strings.ToLower(piece)
		if strings.HasPrefix(lower, "filename*=") {
			val := strings.Trim(strings.TrimSpace(piece[len("filename*="):]), "\"")
			parts := strings.SplitN(val, "'", 3)
			if len(parts) == 3 {
				val = parts[2]
			}
			if unescaped, err := U.PathUnescape(val); err == nil && utf8.ValidString(unescaped) {
				val = unescaped
			}
			candidate = val
			break
		}
		if candidate == "" && strings.HasPrefix(lower, "filename=") {
			val := strings.Trim(strings.TrimSpace(piece[len("filename="):]), "\"")
			if strings.Contains(val, "%") {
				if unescaped, err := U.PathUnescape(val); err == nil && utf8.ValidString(unescaped) {
					val = unescaped
				}
			}
			candidate = val
		}
	}
	return sanitizeProfileName(candidate, true)
}

func resolveSubscriptionTitle(profileTitle string, contentDisposition string) string {
	if title := parseProfileTitle(profileTitle); title != "" {
		return title
	}
	return parseContentDispositionFilename(contentDisposition)
}
