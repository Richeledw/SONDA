import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var player: AudioPlayerManager
    @State private var selectedTab = 0
    @State private var showNowPlaying = false

    var body: some View {
        ZStack(alignment: .bottom) {
            TabView(selection: $selectedTab) {
                HomeTabView()
                    .tabItem {
                        Label("Inicio", systemImage: "house.fill")
                    }
                    .tag(0)

                SearchTabView()
                    .tabItem {
                        Label("Buscar", systemImage: "magnifyingglass")
                    }
                    .tag(1)
            }
            .tint(.purple)

            if let track = player.currentTrack {
                MiniPlayerBar(track: track) {
                    showNowPlaying = true
                }
                .padding(.horizontal, 14)
                .padding(.bottom, 58)
            }
        }
        .preferredColorScheme(.dark)
        .sheet(isPresented: $showNowPlaying) {
            NowPlayingSheetView()
                .environmentObject(player)
        }
    }
}

struct HomeTabView: View {
    @EnvironmentObject private var player: AudioPlayerManager
    @State private var shelves: [SondaShelf] = []
    @State private var isLoading = true

    var body: some View {
        NavigationStack {
            Group {
                if isLoading && shelves.isEmpty {
                    ProgressView("Cargando SONDA…")
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 24) {
                            ForEach(shelves) { shelf in
                                VStack(alignment: .leading, spacing: 12) {
                                    Text(shelf.title)
                                        .font(.title3.bold())
                                        .padding(.horizontal, 16)

                                    ScrollView(.horizontal, showsIndicators: false) {
                                        LazyHStack(spacing: 14) {
                                            ForEach(Array(shelf.tracks.enumerated()), id: \.element.id) { idx, track in
                                                Button {
                                                    player.play(tracks: shelf.tracks, startIndex: idx)
                                                } label: {
                                                    VStack(alignment: .leading, spacing: 6) {
                                                        AsyncImage(url: track.artworkURL) { img in
                                                            img.resizable().scaledToFill()
                                                        } placeholder: {
                                                            Color.white.opacity(0.08)
                                                        }
                                                        .frame(width: 142, height: 142)
                                                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                                                        Text(track.title)
                                                            .font(.subheadline.weight(.semibold))
                                                            .foregroundStyle(.primary)
                                                            .lineLimit(1)

                                                        Text(track.artist)
                                                            .font(.caption)
                                                            .foregroundStyle(.secondary)
                                                            .lineLimit(1)
                                                    }
                                                    .frame(width: 142)
                                                }
                                                .buttonStyle(.plain)
                                            }
                                        }
                                        .padding(.horizontal, 16)
                                    }
                                }
                            }
                        }
                        .padding(.top, 12)
                        .padding(.bottom, 120)
                    }
                    .refreshable {
                        await load(forceFresh: true)
                    }
                }
            }
            .navigationTitle("SONDA")
        }
        .task {
            if shelves.isEmpty {
                await load(forceFresh: false)
            }
        }
    }

    private func load(forceFresh: Bool) async {
        isLoading = true
        if let loaded = try? await InnerTubeClient.shared.fetchHome(forceFresh: forceFresh) {
            shelves = loaded
        }
        isLoading = false
    }
}

struct SearchTabView: View {
    @EnvironmentObject private var player: AudioPlayerManager
    @State private var query = ""
    @State private var results: [SondaTrack] = []
    @State private var isSearching = false

    var body: some View {
        NavigationStack {
            List {
                if isSearching {
                    HStack {
                        Spacer()
                        ProgressView()
                        Spacer()
                    }
                    .listRowBackground(Color.clear)
                }
                ForEach(Array(results.enumerated()), id: \.element.id) { idx, track in
                    Button {
                        player.play(tracks: results, startIndex: idx)
                    } label: {
                        HStack(spacing: 12) {
                            AsyncImage(url: track.artworkURL) { img in
                                img.resizable().scaledToFill()
                            } placeholder: {
                                Color.white.opacity(0.08)
                            }
                            .frame(width: 50, height: 50)
                            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))

                            VStack(alignment: .leading, spacing: 3) {
                                Text(track.title)
                                    .font(.body.weight(.medium))
                                    .lineLimit(1)
                                Text(track.artist)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                        }
                    }
                }
            }
            .listStyle(.plain)
            .navigationTitle("Buscar")
            .searchable(text: $query, prompt: "Canciones, artistas, álbumes")
            .onSubmit(of: .search) {
                Task { await runSearch() }
            }
        }
    }

    private func runSearch() async {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        isSearching = true
        results = (try? await InnerTubeClient.shared.searchSongs(query: trimmed)) ?? []
        isSearching = false
    }
}

struct MiniPlayerBar: View {
    @EnvironmentObject private var player: AudioPlayerManager
    let track: SondaTrack
    let onTap: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            AsyncImage(url: track.artworkURL) { img in
                img.resizable().scaledToFill()
            } placeholder: {
                Color.white.opacity(0.1)
            }
            .frame(width: 44, height: 44)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

            VStack(alignment: .leading, spacing: 2) {
                Text(track.title)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
                Text(track.artist)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer()
            Button {
                player.togglePlayPause()
            } label: {
                Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                    .font(.title3)
                    .frame(width: 40, height: 40)
            }
            Button {
                player.next()
            } label: {
                Image(systemName: "forward.fill")
                    .font(.body)
                    .frame(width: 36, height: 36)
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .background(.ultraThinMaterial, in: Capsule())
        .onTapGesture(perform: onTap)
    }
}

struct NowPlayingSheetView: View {
    @EnvironmentObject private var player: AudioPlayerManager
    @State private var showLyrics = false
    @State private var draggingProgress: Double?

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [Color.purple.opacity(0.35), Color.black],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

            if let track = player.currentTrack {
                VStack(spacing: 22) {
                    Capsule()
                        .fill(.white.opacity(0.35))
                        .frame(width: 38, height: 4)
                        .padding(.top, 10)

                    if showLyrics {
                        ScrollView {
                            LazyVStack(alignment: .leading, spacing: 14) {
                                if player.lyrics.isEmpty {
                                    Text("Sin letra disponible")
                                        .foregroundStyle(.secondary)
                                        .padding(.top, 40)
                                } else {
                                    ForEach(player.lyrics) { line in
                                        Text(line.text)
                                            .font(.title3.weight(.semibold))
                                            .foregroundStyle(line.startSec <= player.currentTime ? .white : .white.opacity(0.45))
                                    }
                                }
                            }
                            .padding(.horizontal, 24)
                        }
                        .frame(maxHeight: 340)
                    } else {
                        AsyncImage(url: track.artworkURL) { img in
                            img.resizable().scaledToFill()
                        } placeholder: {
                            Color.white.opacity(0.1)
                        }
                        .frame(width: 300, height: 300)
                        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                        .shadow(radius: 20)
                    }

                    VStack(alignment: .leading, spacing: 4) {
                        Text(track.title)
                            .font(.title2.bold())
                            .lineLimit(1)
                        Text(track.artist)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 24)

                    VStack(spacing: 6) {
                        Slider(
                            value: Binding(
                                get: { draggingProgress ?? player.currentTime },
                                set: { draggingProgress = $0 }
                            ),
                            in: 0...max(player.duration, 1),
                            onEditingChanged: { editing in
                                if !editing, let target = draggingProgress {
                                    draggingProgress = nil
                                    player.seek(to: target)
                                }
                            }
                        )
                        .tint(.white)

                        HStack {
                            Text(formatSec(draggingProgress ?? player.currentTime))
                            Spacer()
                            Text(formatSec(player.duration))
                        }
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                    }
                    .padding(.horizontal, 24)

                    HStack(spacing: 40) {
                        Button { player.previous() } label: {
                            Image(systemName: "backward.fill").font(.title)
                        }
                        Button { player.togglePlayPause() } label: {
                            Image(systemName: player.isPlaying ? "pause.circle.fill" : "play.circle.fill")
                                .font(.system(size: 64))
                        }
                        Button { player.next() } label: {
                            Image(systemName: "forward.fill").font(.title)
                        }
                    }
                    .foregroundStyle(.white)

                    Button {
                        showLyrics.toggle()
                    } label: {
                        Label(showLyrics ? "Ver portada" : "Ver letra", systemImage: "quote.bubble")
                            .font(.subheadline.weight(.medium))
                            .padding(.horizontal, 18)
                            .padding(.vertical, 10)
                            .background(.white.opacity(0.12), in: Capsule())
                    }
                    .foregroundStyle(.white)

                    Spacer()
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func formatSec(_ s: Double) -> String {
        let total = max(0, Int(s))
        return String(format: "%d:%02d", total / 60, total % 60)
    }
}
