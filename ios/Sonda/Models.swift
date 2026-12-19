import Foundation

struct SondaTrack: Identifiable, Hashable {
    let id: String
    let title: String
    let artist: String
    let artworkURL: URL?
    let durationSec: Int?
}

struct SondaShelf: Identifiable {
    let id = UUID()
    let title: String
    let tracks: [SondaTrack]
}

struct SondaLyricLine: Identifiable, Hashable {
    let id = UUID()
    let startSec: Double
    let text: String
}
