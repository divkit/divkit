#if os(iOS)
import CoreMedia
@testable import LayoutKit
import UIKit
import VGSL
import XCTest

final class VideoBlockSeekTests: XCTestCase {
  func test_twoRapidSeeks_timeEventBetweenCompletions_doesNotUpdateElapsedTime() throws {
    let mockPlayer = MockPlayer()
    let context = VideoBlockSeekTestContext(player: mockPlayer)

    context.configure(elapsedMs: 3000)
    context.configure(elapsedMs: 1000)

    XCTAssertEqual(mockPlayer.pendingSeeks.map(\.position.value), [3000, 1000])
    let completion1 = try XCTUnwrap(mockPlayer.pendingSeeks.first).completion
    let completion2 = try XCTUnwrap(mockPlayer.pendingSeeks.last).completion

    mockPlayer.eventPipe.send(.currentTimeUpdate(2500))
    XCTAssertEqual(context.elapsedWrites, [])
    XCTAssertEqual(context.storedElapsed, 1000)

    completion1()

    mockPlayer.eventPipe.send(.currentTimeUpdate(2200))
    XCTAssertEqual(context.elapsedWrites, [])
    XCTAssertEqual(context.storedElapsed, 1000)

    completion2()

    mockPlayer.eventPipe.send(.currentTimeUpdate(1100))
    XCTAssertEqual(context.elapsedWrites, [1100])
    XCTAssertEqual(context.storedElapsed, 1100)
  }

  func test_seekWithoutCompletion_targetTimeEventResumesElapsedTimeUpdates() {
    let mockPlayer = MockPlayer()
    let context = VideoBlockSeekTestContext(player: mockPlayer)

    context.configure(elapsedMs: 4000)
    XCTAssertEqual(mockPlayer.pendingSeeks.map(\.position.value), [4000])

    mockPlayer.eventPipe.send(.currentTimeUpdate(4000))
    XCTAssertEqual(context.elapsedWrites, [4000])

    context.configure(elapsedMs: 1000)
    XCTAssertEqual(mockPlayer.pendingSeeks.map(\.position.value), [4000, 1000])

    mockPlayer.eventPipe.send(.currentTimeUpdate(3000))
    XCTAssertEqual(context.elapsedWrites, [4000])
    XCTAssertEqual(context.storedElapsed, 1000)

    mockPlayer.eventPipe.send(.currentTimeUpdate(1050))
    mockPlayer.eventPipe.send(.currentTimeUpdate(1200))
    XCTAssertEqual(context.elapsedWrites, [4000, 1050, 1200])
    XCTAssertEqual(context.storedElapsed, 1200)
  }

  func test_seekWithoutCompletion_pauseResumesElapsedTimeUpdates() {
    let mockPlayer = MockPlayer()
    let context = VideoBlockSeekTestContext(player: mockPlayer)

    context.configure(elapsedMs: 4000)
    mockPlayer.eventPipe.send(.currentTimeUpdate(1000))
    XCTAssertEqual(context.elapsedWrites, [])

    mockPlayer.eventPipe.send(.pause)
    mockPlayer.eventPipe.send(.currentTimeUpdate(1200))
    XCTAssertEqual(context.elapsedWrites, [1200])
    XCTAssertEqual(context.storedElapsed, 1200)
  }

  func test_defaultSeekCompletion_staleTimeEventDoesNotOverwriteTarget() {
    let legacyPlayer = LegacyMockPlayer()
    let context = VideoBlockSeekTestContext(player: legacyPlayer)

    context.configure(elapsedMs: 4000)
    XCTAssertEqual(legacyPlayer.seekPositions.map(\.value), [4000])

    legacyPlayer.eventPipe.send(.currentTimeUpdate(1000))
    XCTAssertEqual(context.elapsedWrites, [])
    XCTAssertEqual(context.storedElapsed, 4000)

    legacyPlayer.eventPipe.send(.currentTimeUpdate(4050))
    XCTAssertEqual(context.elapsedWrites, [4050])
    XCTAssertEqual(context.storedElapsed, 4050)
  }
}

final class VideoBlockPreviewTests: XCTestCase {
  @MainActor
  func testQueuedPlayStaysWithItsVideoAndActionsStayWithTheirBlock() async {
    for (changePath, changeURL, paused) in [
      (false, false, false), (true, false, false), (true, false, true), (true, true, false),
    ] {
      let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 100, height: 100))
      let cell = GenericCollectionViewCell(frame: window.bounds)
      window.addSubview(cell)
      let player = MockPlayer()
      let factory = MockPlayerFactory(player: player)
      let loader = PreviewLoader(cancellable: true)
      let source = DeferredPreview(loader: loader)
      let observer = PreviewStateObserver()
      func bind(path: String, url: String, paused: Bool) {
        let block = VideoBlock(widthTrait: .fixed(100), heightTrait: .fixed(100),
          model: VideoBlockViewModel(
            videoData: VideoData(videos: [Video(url: URL(string: url)!)]),
            playbackConfig: .default, preview: source, path: UIElementPath(path)),
          state: .init(state: paused ? .paused : .playing), playerFactory: factory)
        cell.configure(model: block, observer: observer, overscrollDelegate: nil, renderingDelegate: nil)
      }
      bind(path: "A", url: "https://first.video", paused: false)
      XCTAssertNotNil(cell.view?.window)
      player.eventPipe.send(.play)
      bind(path: changePath ? "B" : "A", url: changeURL ? "https://second.video" : "https://first.video", paused: paused)
      loader.finishLoading()
      let keepsPlayback = !paused && !changeURL
      XCTAssertEqual(factory.visiblePreview == nil, keepsPlayback)
      await withCheckedContinuation { done in DispatchQueue.main.async { done.resume() } }
      XCTAssertEqual(factory.visiblePreview == nil, keepsPlayback)
      XCTAssertEqual(loader.cancellables[0].isCancelled, keepsPlayback)
      XCTAssertEqual(observer.playingPaths, changePath ? [] : [UIElementPath("A")])
      withExtendedLifetime(window) {}
    }
  }

  @MainActor
  func testCompletionBeforeQueuedPlayAndNextVideoDoesNotSwallowNewPoster() async {
    let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 100, height: 100))
    let view = VideoBlock.makeBlockView()
    window.addSubview(view)
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let loader = PreviewLoader(cancellable: true)
    let source = DeferredPreview(loader: loader)
    configure(view, preview: source, scale: .fit, factory: factory, isPlaying: true)
    player.eventPipe.send(.play)
    loader.finishLoading()
    XCTAssertNil(factory.visiblePreview)
    XCTAssertTrue(loader.cancellables[0].isCancelled)
    configure(view, preview: source, scale: .fit, factory: factory, videoURL: "https://second.video")
    XCTAssertEqual(loader.requests.count, 2)
    loader.requests.last?(loader.image)
    await withCheckedContinuation { done in DispatchQueue.main.async { done.resume() } }
    XCTAssertTrue(factory.visiblePreview?.image === loader.image)
    withExtendedLifetime(window) {}
  }

  @MainActor
  func test_pausingDuringInitialBufferingShowsPendingPreview() {
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader(cancellable: true)
    let preview = DeferredPreview(loader: loader)
    configure(view, preview: preview, scale: .fit, factory: factory)

    configure(view, preview: preview, scale: .fit, factory: factory, isPlaying: true)
    player.eventPipe.send(.buffering)
    configure(view, preview: preview, scale: .fit, factory: factory)
    loader.finishLoading()

    XCTAssertTrue(factory.visiblePreview?.image === loader.image)
  }

  @MainActor
  func test_playingVideoDoesNotShowLatePreview() {
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader(cancellable: true)
    configure(view, preview: DeferredPreview(loader: loader), scale: .fit, factory: factory)

    player.eventPipe.send(.play)
    XCTAssertTrue(loader.cancellables[0].isCancelled)
    loader.finishLoading()

    XCTAssertNil(factory.visiblePreview)
  }

  @MainActor
  func test_playingVideoDoesNotShowChangedPreview() {
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let view = VideoBlock.makeBlockView()
    let oldLoader = PreviewLoader()
    let newLoader = PreviewLoader()
    configure(
      view, preview: DeferredPreview(loader: oldLoader), scale: .fit,
      factory: factory, isPlaying: true
    )

    player.eventPipe.send(.play)
    configure(
      view, preview: DeferredPreview(loader: newLoader), scale: .fit,
      factory: factory, isPlaying: true
    )
    newLoader.requests.first?(newLoader.image)

    XCTAssertNil(factory.visiblePreview)
  }

  @MainActor
  func test_reusedCellShowsPreviewOfDifferentPausedVideoBlock() throws {
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let cell = GenericCollectionViewCell(frame: .zero)
    let videoData = VideoData(videos: [Video(url: URL(string: "https://video.url")!)])

    func configureCell(path: UIElementPath, preview: ImageHolder?, state: VideoBlockViewState) {
      let block = VideoBlock(
        widthTrait: .fixed(100),
        heightTrait: .fixed(100),
        model: VideoBlockViewModel(
          videoData: videoData,
          playbackConfig: .default,
          preview: preview,
          path: path
        ),
        state: state,
        playerFactory: factory
      )
      cell.configure(model: block, observer: nil, overscrollDelegate: nil, renderingDelegate: nil)
    }

    configureCell(path: UIElementPath("first_video"), preview: nil, state: .init(state: .playing))
    let firstView = try XCTUnwrap(cell.view)
    player.eventPipe.send(.play)

    let loader = PreviewLoader()
    configureCell(
      path: UIElementPath("second_video"),
      preview: DeferredPreview(loader: loader),
      state: .init(state: .paused)
    )
    XCTAssertTrue(cell.view === firstView)

    loader.requests.first?(loader.image)
    XCTAssertTrue(factory.visiblePreview?.image === loader.image)
  }

  @MainActor
  func test_pausedVideoShowsPendingPreviewAfterScaleChanges() throws {
    let factory = MockPlayerFactory(player: MockPlayer())
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader()
    configure(view, preview: DeferredPreview(loader: loader), scale: .fit, factory: factory)
    configure(view, preview: DeferredPreview(loader: loader), scale: .fill, factory: factory)

    loader.finishLoading()

    let preview = try XCTUnwrap(factory.visiblePreview)
    XCTAssertNotNil(preview.image)
    XCTAssertEqual(preview.contentMode, .scaleAspectFill)
  }

  @MainActor
  func test_changedVideoShowsPreviouslyLoadedPreviewWithoutReloading() throws {
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader()
    configure(view, preview: DeferredPreview(loader: loader), scale: .fit, factory: factory)
    loader.finishLoading()
    let image = try XCTUnwrap(factory.visiblePreview?.image)

    player.eventPipe.send(.play)
    XCTAssertNil(factory.visiblePreview)
    configure(
      view,
      preview: DeferredPreview(loader: loader),
      scale: .fit,
      factory: factory,
      videoURL: "https://other.video"
    )

    XCTAssertTrue(factory.visiblePreview?.image === image)
    XCTAssertEqual(loader.requests.count, 1)
  }

  @MainActor
  func test_changedVideoKeepsPendingPreview() {
    let factory = MockPlayerFactory(player: MockPlayer())
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader()
    configure(view, preview: DeferredPreview(loader: loader), scale: .fit, factory: factory)
    configure(
      view,
      preview: DeferredPreview(loader: loader),
      scale: .fit,
      factory: factory,
      videoURL: "https://other.video"
    )

    XCTAssertEqual(loader.requests.count, 1)
    loader.finishLoading()
    XCTAssertNotNil(factory.visiblePreview?.image)
  }

  @MainActor
  func test_previewAcceptsUpdatedImageFromCurrentRequest() {
    let factory = MockPlayerFactory(player: MockPlayer())
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader()
    configure(view, preview: DeferredPreview(loader: loader), scale: .fit, factory: factory)
    loader.finishLoading()

    let updatedImage = UIImage()
    loader.finishLoading(image: updatedImage)

    XCTAssertTrue(factory.visiblePreview?.image === updatedImage)
  }

  @MainActor
  func test_changedPreviewCancelsOldRequestAndIgnoresItsLateResult() {
    let factory = MockPlayerFactory(player: MockPlayer())
    let view = VideoBlock.makeBlockView()
    let oldLoader = PreviewLoader(cancellable: true)
    let newLoader = PreviewLoader(color: .blue)
    let oldSource = DeferredPreview(loader: oldLoader)
    configure(view, preview: oldSource, scale: .fit, factory: factory)
    configure(view, preview: DeferredPreview(loader: newLoader), scale: .fit, factory: factory)

    XCTAssertTrue(oldLoader.cancellables[0].isCancelled)
    withExtendedLifetime(oldSource) {
      oldLoader.finishLoading()
    }
    XCTAssertNil(factory.visiblePreview)

    newLoader.finishLoading()
    XCTAssertTrue(factory.visiblePreview?.image === newLoader.image)
  }

  @MainActor
  func test_failedReplacementPreviewDoesNotShowOldImageOrBlackView() {
    let factory = MockPlayerFactory(player: MockPlayer())
    let view = VideoBlock.makeBlockView()
    let oldLoader = PreviewLoader()
    let newLoader = PreviewLoader()
    configure(view, preview: DeferredPreview(loader: oldLoader), scale: .fit, factory: factory)
    oldLoader.finishLoading()
    configure(view, preview: DeferredPreview(loader: newLoader), scale: .fit, factory: factory)

    XCTAssertNil(factory.visiblePreview)
    newLoader.finishLoading(succeeds: false)
    XCTAssertNil(factory.visiblePreview)
  }

  @MainActor
  func test_removedPreviewCancelsRequestAndIgnoresLateResult() {
    let factory = MockPlayerFactory(player: MockPlayer())
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader(cancellable: true)
    configure(view, preview: DeferredPreview(loader: loader), scale: .fit, factory: factory)
    configure(view, preview: nil, scale: .fit, factory: factory)

    XCTAssertTrue(loader.cancellables[0].isCancelled)
    loader.finishLoading()
    XCTAssertNil(factory.visiblePreview)
  }

  @MainActor
  func test_newVideoLoadsSamePreviewAfterPlaybackCancelledItsRequest() {
    let player = MockPlayer()
    let factory = MockPlayerFactory(player: player)
    let view = VideoBlock.makeBlockView()
    let loader = PreviewLoader(cancellable: true)
    let source = DeferredPreview(loader: loader)
    configure(view, preview: source, scale: .fit, factory: factory)
    player.eventPipe.send(.play)
    XCTAssertTrue(loader.cancellables[0].isCancelled)
    configure(view, preview: source, scale: .fit, factory: factory, videoURL: "https://other.video")

    XCTAssertEqual(loader.requests.count, 2)
    guard let completion = loader.requests.dropFirst().first else {
      XCTFail("New video did not start a new preview request")
      return
    }
    completion(loader.image)
    XCTAssertNotNil(factory.visiblePreview?.image)
  }

  @MainActor
  private func configure(
    _ view: BlockView,
    preview: ImageHolder?,
    scale: VideoScale,
    factory: MockPlayerFactory,
    videoURL: String = "https://video.url",
    isPlaying: Bool = false
  ) {
    VideoBlock(
      widthTrait: .fixed(100),
      heightTrait: .fixed(100),
      model: VideoBlockViewModel(
        videoData: VideoData(videos: [Video(url: URL(string: videoURL)!)]),
        playbackConfig: .default,
        preview: preview,
        path: UIElementPath("test_video"),
        scale: scale
      ),
      state: VideoBlockViewState(state: isPlaying ? .playing : .paused),
      playerFactory: factory
    ).configureBlockView(view, observer: nil, overscrollDelegate: nil, renderingDelegate: nil)
  }
}

private final class PreviewStateObserver: ElementStateObserver {
  var playingPaths: [UIElementPath] = []
  func elementStateChanged(_ state: ElementState, forPath path: UIElementPath) {
    if (state as? VideoBlockViewState)?.state == .playing { playingPaths.append(path) }
  }
}

private final class PreviewLoader {
  private(set) var image: UIImage
  var requests: [@MainActor (Image?) -> Void] = []
  var cancellables: [PreviewRequest] = []
  let cancellable: Bool

  init(cancellable: Bool = false, color: UIColor = .red) {
    self.cancellable = cancellable
    self.image = UIGraphicsImageRenderer(size: CGSize(width: 2, height: 3)).image { context in
      color.setFill()
      context.fill(CGRect(x: 0, y: 0, width: 2, height: 3))
    }
  }

  @MainActor
  func finishLoading(request: Int = 0, succeeds: Bool = true) {
    requests[request](succeeds ? image : nil)
  }

  @MainActor
  func finishLoading(image: Image) {
    self.image = image
    finishLoading()
  }
}

private final class PreviewRequest: Cancellable, @unchecked Sendable {
  private(set) var isCancelled = false

  func cancel() {
    isCancelled = true
  }
}

private final class DeferredPreview: ImageHolder {
  let placeholder: ImagePlaceholder? = nil
  let debugDescription = "DeferredPreview"

  private let loader: PreviewLoader

  var image: Image? { loader.image }

  init(loader: PreviewLoader) {
    self.loader = loader
  }

  func requestImageWithCompletion(_ completion: @escaping @MainActor (Image?) -> Void)
    -> Cancellable? {
    loader.requests.append { [weak self] image in
      guard self != nil else { return }
      completion(image)
    }
    guard loader.cancellable else { return nil }
    let request = PreviewRequest()
    loader.cancellables.append(request)
    return request
  }

  func reused(with _: ImagePlaceholder?, remoteImageURL _: URL?) -> ImageHolder? {
    nil
  }

  func equals(_ other: ImageHolder) -> Bool {
    (other as? DeferredPreview)?.loader === loader
  }
}

private final class MockPlayer: Player {
  struct PendingSeek {
    let position: CMTime
    let completion: () -> Void
  }

  let eventPipe = SignalPipe<PlayerEvent>()

  private(set) var pendingSeeks: [PendingSeek] = []

  var signal: Signal<PlayerEvent> {
    eventPipe.signal
  }

  func set(data _: VideoData, config _: PlaybackConfig) {}
  func play() {}
  func pause() {}
  func set(isMuted _: Bool) {}

  func seek(to position: CMTime) {
    seek(to: position, completion: {})
  }

  func seek(to position: CMTime, completion: @escaping () -> Void) {
    pendingSeeks.append(PendingSeek(position: position, completion: completion))
  }
}

private final class VideoBlockSeekTestContext {
  private(set) var storedElapsed = 0
  private(set) var elapsedWrites: [Int] = []

  private let player: Player

  private lazy var elapsedProperty = Property<Int>(
    getter: { [unowned self] in storedElapsed },
    setter: { [unowned self] in
      storedElapsed = $0
      elapsedWrites.append($0)
    }
  )

  private lazy var elapsedBinding = Binding(name: "elapsed", value: elapsedProperty)
  private lazy var factory = MockPlayerFactory(player: player)
  private let view = VideoBlock.makeBlockView()

  init(player: Player) {
    self.player = player
  }

  func configure(elapsedMs: Int) {
    storedElapsed = elapsedMs
    VideoBlock(
      widthTrait: .fixed(100),
      heightTrait: .fixed(100),
      model: VideoBlockViewModel(
        videoData: VideoData(videos: []),
        playbackConfig: .default,
        elapsedTime: elapsedBinding,
        path: UIElementPath("test_video")
      ),
      state: VideoBlockViewState(state: .playing),
      playerFactory: factory
    ).configureBlockView(view, observer: nil, overscrollDelegate: nil, renderingDelegate: nil)
  }
}

private final class LegacyMockPlayer: Player {
  let eventPipe = SignalPipe<PlayerEvent>()

  private(set) var seekPositions: [CMTime] = []

  var signal: Signal<PlayerEvent> {
    eventPipe.signal
  }

  func set(data _: VideoData, config _: PlaybackConfig) {}
  func play() {}
  func pause() {}
  func set(isMuted _: Bool) {}

  func seek(to position: CMTime) {
    seekPositions.append(position)
  }
}

private final class MockPlayerFactory: PlayerFactory {
  private let player: Player
  private lazy var playerView = MockPlayerView()

  var visiblePreview: UIImageView? {
    playerView.subviews.compactMap { $0 as? UIImageView }.first { !$0.isHidden }
  }

  init(player: Player) {
    self.player = player
  }

  func makePlayer(data _: VideoData?, config _: PlaybackConfig?) -> Player {
    player
  }

  func makePlayerView() -> PlayerView {
    playerView
  }
}

private final class MockPlayerView: UIView, PlayerView {
  var videoRatio: CGFloat? {
    nil
  }

  func onVisibleBoundsChanged(from _: CGRect, to _: CGRect) {}
  func attach(player _: Player) {}
}

#endif
