import Foundation

actor InnerTubeClient {
    static let shared = InnerTubeClient()

    private let origin = "https://music.youtube.com"
    private let webUA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"
    private let iosUA = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1 like Mac OS X;)"
    private var cachedVersion = "1.20261006.10.00"
    private var cachedVisitorData = ""

    private func ensureWebContext(forceFresh: Bool = false) async {
        if !forceFresh && !cachedVisitorData.isEmpty { return }
        guard let url = URL(string: origin) else { return }
        var req = URLRequest(url: url)
        req.setValue(webUA, forHTTPHeaderField: "User-Agent")
        req.setValue("SOCS=CAISAiAD", forHTTPHeaderField: "Cookie")
        guard let (data, _) = try? await URLSession.shared.data(for: req),
              let html = String(data: data, encoding: .utf8) else { return }
        if let vd = matchFirst(in: html, pattern: "\"VISITOR_DATA\":\"([^\"]+)\"") {
            cachedVisitorData = vd
        }
        if let ver = matchFirst(in: html, pattern: "\"INNERTUBE_CLIENT_VERSION\":\"([^\"]+)\"") {
            cachedVersion = ver
        }
    }

    func fetchHome(forceFresh: Bool = false) async throws -> [SondaShelf] {
        await ensureWebContext(forceFresh: forceFresh)
        let json = try await postWebRemix(endpoint: "browse", body: ["browseId": "FEmusic_home"])
        return parseHomeShelves(json)
    }

    func searchSongs(query: String) async throws -> [SondaTrack] {
        await ensureWebContext()
        let json = try await postWebRemix(
            endpoint: "search",
            body: [
                "query": query,
                "params": "EgWKAQIIAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"
            ]
        )
        return parseSearchTracks(json)
    }

    func resolveStreamURL(videoId: String) async throws -> URL? {
        await ensureWebContext()
        guard let url = URL(string: "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false") else {
            return nil
        }
        var clientObj: [String: Any] = [
            "clientName": "IOS",
            "clientVersion": "19.45.4",
            "deviceMake": "Apple",
            "deviceModel": "iPhone16,2",
            "osName": "iPhone",
            "osVersion": "18.1.0.22B83",
            "hl": Locale.current.language.languageCode?.identifier ?? "en",
            "gl": Locale.current.region?.identifier ?? "US"
        ]
        if !cachedVisitorData.isEmpty {
            clientObj["visitorData"] = cachedVisitorData
        }
        let payload: [String: Any] = [
            "videoId": videoId,
            "context": ["client": clientObj],
            "contentCheckOk": true,
            "racyCheckOk": true
        ]
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.setValue(iosUA, forHTTPHeaderField: "User-Agent")
        req.setValue("5", forHTTPHeaderField: "X-YouTube-Client-Name")
        req.setValue("19.45.4", forHTTPHeaderField: "X-YouTube-Client-Version")
        if !cachedVisitorData.isEmpty {
            req.setValue(cachedVisitorData, forHTTPHeaderField: "X-Goog-Visitor-Id")
        }
        req.httpBody = try JSONSerialization.data(withJSONObject: payload)

        let (data, _) = try await URLSession.shared.data(for: req)
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let streaming = root["streamingData"] as? [String: Any] else { return nil }

        if let hls = streaming["hlsManifestUrl"] as? String, let hlsURL = URL(string: hls) {
            return hlsURL
        }
        if let adaptive = streaming["adaptiveFormats"] as? [[String: Any]] {
            let audioOnly = adaptive.filter { ($0["mimeType"] as? String)?.hasPrefix("audio/mp4") == true }
            let best = audioOnly.max { ($0["bitrate"] as? Int ?? 0) < ($1["bitrate"] as? Int ?? 0) }
            if let raw = best?["url"] as? String, let u = URL(string: raw) {
                return u
            }
        }
        return nil
    }

    func fetchLyrics(title: String, artist: String) async -> [SondaLyricLine] {
        var comps = URLComponents(string: "https://lrclib.net/api/get")
        comps?.queryItems = [
            URLQueryItem(name: "track_name", value: title),
            URLQueryItem(name: "artist_name", value: artist)
        ]
        guard let url = comps?.url,
              let (data, _) = try? await URLSession.shared.data(from: url),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        if let synced = obj["syncedLyrics"] as? String, !synced.isEmpty {
            return parseLRC(synced)
        }
        if let plain = obj["plainLyrics"] as? String, !plain.isEmpty {
            return plain.split(separator: "\n").map { SondaLyricLine(startSec: 0, text: String($0)) }
        }
        return []
    }

    private func postWebRemix(endpoint: String, body: [String: Any]) async throws -> [String: Any] {
        guard let url = URL(string: "\(origin)/youtubei/v1/\(endpoint)?prettyPrint=false") else {
            return [:]
        }
        var payload = body
        payload["context"] = [
            "client": [
                "clientName": "WEB_REMIX",
                "clientVersion": cachedVersion,
                "hl": Locale.current.language.languageCode?.identifier ?? "en",
                "gl": Locale.current.region?.identifier ?? "US",
                "visitorData": cachedVisitorData
            ]
        ]
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.setValue(webUA, forHTTPHeaderField: "User-Agent")
        req.setValue(origin, forHTTPHeaderField: "Origin")
        req.setValue("\(origin)/", forHTTPHeaderField: "Referer")
        req.setValue("SOCS=CAISAiAD", forHTTPHeaderField: "Cookie")
        req.setValue("67", forHTTPHeaderField: "X-YouTube-Client-Name")
        req.setValue(cachedVersion, forHTTPHeaderField: "X-YouTube-Client-Version")
        if !cachedVisitorData.isEmpty {
            req.setValue(cachedVisitorData, forHTTPHeaderField: "X-Goog-Visitor-Id")
        }
        req.httpBody = try JSONSerialization.data(withJSONObject: payload)
        let (data, _) = try await URLSession.shared.data(for: req)
        return (try JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
    }

    private func parseHomeShelves(_ root: [String: Any]) -> [SondaShelf] {
        guard let contents = root["contents"] as? [String: Any],
              let single = contents["singleColumnBrowseResultsRenderer"] as? [String: Any],
              let tabs = single["tabs"] as? [[String: Any]],
              let tab = tabs.first?["tabRenderer"] as? [String: Any],
              let tabContent = tab["content"] as? [String: Any],
              let sectionList = tabContent["sectionListRenderer"] as? [String: Any],
              let sections = sectionList["contents"] as? [[String: Any]] else { return [] }

        var shelves: [SondaShelf] = []
        for sec in sections {
            guard let carousel = sec["musicCarouselShelfRenderer"] as? [String: Any] else { continue }
            let header = (carousel["header"] as? [String: Any])?["musicCarouselShelfBasicHeaderRenderer"] as? [String: Any]
            let titleRuns = (header?["title"] as? [String: Any])?["runs"] as? [[String: Any]] ?? []
            let title = titleRuns.compactMap { $0["text"] as? String }.joined()
            let items = carousel["contents"] as? [[String: Any]] ?? []
            var tracks: [SondaTrack] = []
            for item in items {
                if let r = item["musicResponsiveListItemRenderer"] as? [String: Any],
                   let t = parseListItem(r) {
                    tracks.append(t)
                } else if let r = item["musicTwoRowItemRenderer"] as? [String: Any],
                          let t = parseTwoRowItem(r) {
                    tracks.append(t)
                }
            }
            if !tracks.isEmpty {
                shelves.append(SondaShelf(title: title.isEmpty ? "SONDA" : title, tracks: tracks))
            }
        }
        return shelves
    }

    private func parseSearchTracks(_ root: [String: Any]) -> [SondaTrack] {
        guard let contents = root["contents"] as? [String: Any],
              let tabbed = contents["tabbedSearchResultsRenderer"] as? [String: Any],
              let tabs = tabbed["tabs"] as? [[String: Any]],
              let tab = tabs.first?["tabRenderer"] as? [String: Any],
              let tabContent = tab["content"] as? [String: Any],
              let sectionList = tabContent["sectionListRenderer"] as? [String: Any],
              let sections = sectionList["contents"] as? [[String: Any]] else { return [] }

        var tracks: [SondaTrack] = []
        for sec in sections {
            guard let shelf = sec["musicShelfRenderer"] as? [String: Any],
                  let items = shelf["contents"] as? [[String: Any]] else { continue }
            for item in items {
                if let r = item["musicResponsiveListItemRenderer"] as? [String: Any],
                   let t = parseListItem(r) {
                    tracks.append(t)
                }
            }
        }
        return tracks
    }

    private func parseListItem(_ r: [String: Any]) -> SondaTrack? {
        let vid = (r["playlistItemData"] as? [String: Any])?["videoId"] as? String
            ?? (((((r["overlay"] as? [String: Any])?["musicItemThumbnailOverlayRenderer"] as? [String: Any])?["content"] as? [String: Any])?["musicPlayButtonRenderer"] as? [String: Any])?["playNavigationEndpoint"] as? [String: Any])?["watchEndpoint"].flatMap { ($0 as? [String: Any])?["videoId"] as? String }
        guard let videoId = vid, !videoId.isEmpty else { return nil }

        let cols = r["flexColumns"] as? [[String: Any]] ?? []
        let title = extractFlexText(cols, index: 0)
        let subtitle = extractFlexText(cols, index: 1)
        let artist = subtitle.components(separatedBy: " • ").first ?? subtitle
        let thumbs = ((r["thumbnail"] as? [String: Any])?["musicThumbnailRenderer"] as? [String: Any])?["thumbnail"] as? [String: Any]
        let thumbArr = thumbs?["thumbnails"] as? [[String: Any]] ?? []
        let artURL = (thumbArr.last?["url"] as? String).flatMap { URL(string: $0) }
        return SondaTrack(id: videoId, title: title, artist: artist, artworkURL: artURL, durationSec: nil)
    }

    private func parseTwoRowItem(_ r: [String: Any]) -> SondaTrack? {
        let nav = r["navigationEndpoint"] as? [String: Any]
        guard let videoId = (nav?["watchEndpoint"] as? [String: Any])?["videoId"] as? String, !videoId.isEmpty else {
            return nil
        }
        let titleRuns = (r["title"] as? [String: Any])?["runs"] as? [[String: Any]] ?? []
        let subRuns = (r["subtitle"] as? [String: Any])?["runs"] as? [[String: Any]] ?? []
        let title = titleRuns.compactMap { $0["text"] as? String }.joined()
        let artist = subRuns.compactMap { $0["text"] as? String }.joined()
        let thumbs = ((r["thumbnailRenderer"] as? [String: Any])?["musicThumbnailRenderer"] as? [String: Any])?["thumbnail"] as? [String: Any]
        let thumbArr = thumbs?["thumbnails"] as? [[String: Any]] ?? []
        let artURL = (thumbArr.last?["url"] as? String).flatMap { URL(string: $0) }
        return SondaTrack(id: videoId, title: title, artist: artist, artworkURL: artURL, durationSec: nil)
    }

    private func extractFlexText(_ cols: [[String: Any]], index: Int) -> String {
        guard index < cols.count,
              let renderer = cols[index]["musicResponsiveListItemFlexColumnRenderer"] as? [String: Any],
              let text = renderer["text"] as? [String: Any],
              let runs = text["runs"] as? [[String: Any]] else { return "" }
        return runs.compactMap { $0["text"] as? String }.joined()
    }

    private func parseLRC(_ raw: String) -> [SondaLyricLine] {
        let regex = try? NSRegularExpression(pattern: #"\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)"#)
        var out: [SondaLyricLine] = []
        for line in raw.split(separator: "\n") {
            let str = String(line)
            let range = NSRange(str.startIndex..., in: str)
            guard let m = regex?.firstMatch(in: str, range: range),
                  let rMin = Range(m.range(at: 1), in: str),
                  let rSec = Range(m.range(at: 2), in: str),
                  let rText = Range(m.range(at: 4), in: str) else { continue }
            let mins = Double(str[rMin]) ?? 0
            let secs = Double(str[rSec]) ?? 0
            let frac: Double
            if let rFrac = Range(m.range(at: 3), in: str) {
                let rawFrac = String(str[rFrac])
                frac = (Double(rawFrac) ?? 0) / pow(10.0, Double(rawFrac.count))
            } else {
                frac = 0
            }
            let text = str[rText].trimmingCharacters(in: .whitespaces)
            if !text.isEmpty {
                out.append(SondaLyricLine(startSec: mins * 60.0 + secs + frac, text: text))
            }
        }
        return out
    }

    private func matchFirst(in text: String, pattern: String) -> String? {
        guard let regex = try? NSRegularExpression(pattern: pattern) else { return nil }
        let range = NSRange(text.startIndex..., in: text)
        guard let match = regex.firstMatch(in: text, range: range),
              match.numberOfRanges > 1,
              let r = Range(match.range(at: 1), in: text) else { return nil }
        return String(text[r])
    }
}
