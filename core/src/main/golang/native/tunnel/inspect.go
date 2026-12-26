package tunnel

import (
	"context"
	"runtime"
	"sort"
	"strings"
	"time"

	"github.com/metacubex/mihomo/component/resolver"
	C "github.com/metacubex/mihomo/constant"
	"github.com/metacubex/mihomo/tunnel"
	"github.com/metacubex/mihomo/tunnel/statistic"
)

type RuntimeRule struct {
	Index    int    `json:"index"`
	Type     string `json:"type"`
	Payload  string `json:"payload"`
	Proxy    string `json:"proxy"`
	Size     int    `json:"size"`
	HitCount uint64 `json:"hitCount"`
	Disabled bool   `json:"disabled"`
}

type ConnectionItem struct {
	ID          string   `json:"id"`
	Network     string   `json:"network"`
	Type        string   `json:"type"`
	Host        string   `json:"host"`
	DstIP       string   `json:"dstIP"`
	DstPort     uint16   `json:"dstPort"`
	Process     string   `json:"process"`
	Chains      []string `json:"chains"`
	Rule        string   `json:"rule"`
	RulePayload string   `json:"rulePayload"`
	Upload      int64    `json:"upload"`
	Download    int64    `json:"download"`
	StartMillis int64    `json:"startMillis"`
}

type ConnectionsSnapshot struct {
	UploadTotal   int64             `json:"uploadTotal"`
	DownloadTotal int64             `json:"downloadTotal"`
	Memory        uint64            `json:"memory"`
	Connections   []*ConnectionItem `json:"connections"`
}

type RuntimeStats struct {
	AllocBytes     uint64 `json:"allocBytes"`
	SysBytes       uint64 `json:"sysBytes"`
	HeapInuseBytes uint64 `json:"heapInuseBytes"`
	RssBytes       uint64 `json:"rssBytes"`
	Goroutines     int    `json:"goroutines"`
}

type DnsQueryResult struct {
	Host       string   `json:"host"`
	RecordType string   `json:"recordType"`
	Addresses  []string `json:"addresses"`
	ElapsedMs  int64    `json:"elapsedMs"`
	Error      string   `json:"error,omitempty"`
}

func QueryRules() []*RuntimeRule {
	rawRules := tunnel.Rules()
	result := make([]*RuntimeRule, 0, len(rawRules))
	for idx, rule := range rawRules {
		item := &RuntimeRule{
			Index:   idx,
			Type:    rule.RuleType().String(),
			Payload: rule.Payload(),
			Proxy:   rule.Adapter(),
			Size:    -1,
		}
		if rw, ok := rule.(C.RuleWrapper); ok {
			item.HitCount = rw.HitCount()
			item.Disabled = rw.IsDisabled()
			rule = rw.Unwrap()
		}
		if rule.RuleType() == C.GEOIP || rule.RuleType() == C.GEOSITE {
			if rg, ok := rule.(C.RuleGroup); ok {
				item.Size = rg.GetRecodeSize()
			}
		}
		result = append(result, item)
	}
	return result
}

func QueryConnections() *ConnectionsSnapshot {
	snap := statistic.DefaultManager.Snapshot()
	items := make([]*ConnectionItem, 0, len(snap.Connections))
	for _, info := range snap.Connections {
		if info == nil {
			continue
		}
		host := ""
		dstIP := ""
		var dstPort uint16
		network := ""
		connType := ""
		process := ""
		if info.Metadata != nil {
			host = info.Metadata.Host
			if host == "" {
				host = info.Metadata.SniffHost
			}
			if info.Metadata.DstIP.IsValid() {
				dstIP = info.Metadata.DstIP.String()
			}
			dstPort = info.Metadata.DstPort
			network = info.Metadata.NetWork.String()
			connType = info.Metadata.Type.String()
			process = info.Metadata.Process
		}
		chains := make([]string, len(info.Chain))
		copy(chains, info.Chain)
		items = append(items, &ConnectionItem{
			ID:          info.UUID.String(),
			Network:     network,
			Type:        connType,
			Host:        host,
			DstIP:       dstIP,
			DstPort:     dstPort,
			Process:     process,
			Chains:      chains,
			Rule:        info.Rule,
			RulePayload: info.RulePayload,
			Upload:      info.UploadTotal.Load(),
			Download:    info.DownloadTotal.Load(),
			StartMillis: info.Start.UnixMilli(),
		})
	}
	sort.Slice(items, func(i, j int) bool {
		return items[i].StartMillis > items[j].StartMillis
	})
	return &ConnectionsSnapshot{
		UploadTotal:   snap.UploadTotal,
		DownloadTotal: snap.DownloadTotal,
		Memory:        snap.Memory,
		Connections:   items,
	}
}

func CloseConnection(id string) bool {
	if c := statistic.DefaultManager.Get(id); c != nil {
		_ = c.Close()
		return true
	}
	return false
}

func QueryRuntimeStats() *RuntimeStats {
	var mem runtime.MemStats
	runtime.ReadMemStats(&mem)
	return &RuntimeStats{
		AllocBytes:     mem.Alloc,
		SysBytes:       mem.Sys,
		HeapInuseBytes: mem.HeapInuse,
		RssBytes:       statistic.DefaultManager.Memory(),
		Goroutines:     runtime.NumGoroutine(),
	}
}

func UrlTestProxy(name string, testUrl string, timeoutMs int) int {
	p := tunnel.Proxies()[name]
	if p == nil {
		return 0
	}
	if strings.TrimSpace(testUrl) == "" {
		testUrl = "https://www.gstatic.com/generate_204"
	}
	if timeoutMs <= 0 {
		timeoutMs = 5000
	}
	ctx, cancel := context.WithTimeout(context.Background(), time.Duration(timeoutMs)*time.Millisecond)
	defer cancel()
	delay, err := p.URLTest(ctx, testUrl, nil)
	if err != nil {
		return 0
	}
	return int(delay)
}

func QueryDns(host string, recordType string) *DnsQueryResult {
	cleanHost := strings.TrimSpace(host)
	cleanType := strings.ToUpper(strings.TrimSpace(recordType))
	if cleanType == "" {
		cleanType = "A"
	}
	res := &DnsQueryResult{
		Host:       cleanHost,
		RecordType: cleanType,
		Addresses:  []string{},
	}
	if cleanHost == "" {
		res.Error = "empty host"
		return res
	}
	ctx, cancel := context.WithTimeout(context.Background(), 4*time.Second)
	defer cancel()
	start := time.Now()

	var (
		addrs []string
		err   error
	)
	switch cleanType {
	case "AAAA":
		ips, e := resolver.LookupIPv6(ctx, cleanHost)
		err = e
		for _, ip := range ips {
			addrs = append(addrs, ip.String())
		}
	case "ALL":
		ips, e := resolver.LookupIP(ctx, cleanHost)
		err = e
		for _, ip := range ips {
			addrs = append(addrs, ip.String())
		}
	default:
		ips, e := resolver.LookupIPv4(ctx, cleanHost)
		err = e
		for _, ip := range ips {
			addrs = append(addrs, ip.String())
		}
	}

	res.ElapsedMs = time.Since(start).Milliseconds()
	if err != nil {
		res.Error = err.Error()
		return res
	}
	res.Addresses = addrs
	return res
}

func FlushDnsCache() {
	resolver.ClearCache()
	_ = resolver.FlushFakeIP()
}
