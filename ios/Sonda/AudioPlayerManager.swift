import AVFoundation
import Foundation
import MediaPlayer

@MainActor
final class AudioPlayerManager: ObservableObject {
    @Published var currentTrack: SondaTrack?
    @Published var queue: [SondaTrack] = []
    @Published var queueIndex: Int = 0
    @Published var isPlaying: Bool = false
    @Published var isLoading: Bool = false
    @Published var currentTime: Double = 0
    @Published var duration: Double = 0
    @Published var lyrics: [SondaLyricLine] = []

    private let player = AVPlayer()
    private var timeObserver: Any?
    private var endObserver: NSObjectProtocol?

    init() {
        configureAudioSession()
        configureRemoteCommands()
        observeProgress()
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default)
        try? session.setActive(true)
    }

    private func configureRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.resume() }
            return .success
        }
        center.pauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.pause() }
            return .success
        }
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.togglePlayPause() }
            return .success
        }
        center.nextTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.next() }
            return .success
        }
        center.previousTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.previous() }
            return .success
        }
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let posEvent = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            Task { @MainActor in self?.seek(to: posEvent.positionTime) }
            return .success
        }
    }

    private func observeProgress() {
        let interval = CMTime(seconds: 0.25, preferredTimescale: 600)
        timeObserver = player.addPeriodicTimeObserver(forInterval: interval, queue: .main) { [weak self] time in
            guard let self else { return }
            self.currentTime = time.seconds.isFinite ? max(0, time.seconds) : 0
            if let dur = self.player.currentItem?.duration.seconds, dur.isFinite, dur > 0 {
                self.duration = dur
            }
            self.updateNowPlayingInfo()
        }
        endObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor in self?.next() }
        }
    }

    func play(tracks: [SondaTrack], startIndex: Int) {
        guard !tracks.isEmpty, tracks.indices.contains(startIndex) else { return }
        queue = tracks
        queueIndex = startIndex
        loadAndPlay(tracks[startIndex])
    }

    func play(_ track: SondaTrack) {
        play(tracks: [track], startIndex: 0)
    }

    private func loadAndPlay(_ track: SondaTrack) {
        currentTrack = track
        isLoading = true
        currentTime = 0
        duration = Double(track.durationSec ?? 0)
        lyrics = []
        updateNowPlayingInfo()

        Task {
            async let streamTask = try? InnerTubeClient.shared.resolveStreamURL(videoId: track.id)
            async let lyricsTask = InnerTubeClient.shared.fetchLyrics(title: track.title, artist: track.artist)

            let streamURL = await streamTask
            if currentTrack?.id == track.id, let url = streamURL {
                let item = AVPlayerItem(url: url)
                player.replaceCurrentItem(with: item)
                player.play()
                isPlaying = true
                isLoading = false
                updateNowPlayingInfo()
            } else if currentTrack?.id == track.id {
                isLoading = false
                isPlaying = false
            }

            let loadedLyrics = await lyricsTask
            if currentTrack?.id == track.id {
                lyrics = loadedLyrics
            }
        }
    }

    func togglePlayPause() {
        if isPlaying { pause() } else { resume() }
    }

    func pause() {
        player.pause()
        isPlaying = false
        updateNowPlayingInfo()
    }

    func resume() {
        player.play()
        isPlaying = true
        updateNowPlayingInfo()
    }

    func next() {
        guard queueIndex + 1 < queue.count else { return }
        queueIndex += 1
        loadAndPlay(queue[queueIndex])
    }

    func previous() {
        if currentTime > 3.0 {
            seek(to: 0)
            return
        }
        guard queueIndex - 1 >= 0 else { return }
        queueIndex -= 1
        loadAndPlay(queue[queueIndex])
    }

    func seek(to seconds: Double) {
        let clamped = max(0, min(seconds, max(duration, 1)))
        player.seek(to: CMTime(seconds: clamped, preferredTimescale: 600), toleranceBefore: .zero, toleranceAfter: .zero)
        currentTime = clamped
        updateNowPlayingInfo()
    }

    private func updateNowPlayingInfo() {
        guard let track = currentTrack else { return }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: track.title,
            MPMediaItemPropertyArtist: track.artist,
            MPNowPlayingInfoPropertyElapsedPlaybackTime: currentTime,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
        if duration > 0 {
            info[MPMediaItemPropertyPlaybackDuration] = duration
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }
}
