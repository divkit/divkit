#if os(iOS)
import CoreMedia
import Foundation
import UIKit
import VGSL

extension VideoBlock {
  public static func makeBlockView() -> BlockView {
    VideoBlockView()
  }

  public func canConfigureBlockView(_ view: BlockView) -> Bool {
    view is VideoBlockView
  }

  public func configureBlockView(
    _ view: BlockView,
    observer: ElementStateObserver?,
    overscrollDelegate _: ScrollDelegate?,
    renderingDelegate _: RenderingDelegate?
  ) {
    let videoView = view as! VideoBlockView
    videoView.playerFactory = playerFactory
    videoView.configure(with: model, state: state)
    videoView.state = state
    videoView.observer = observer
  }
}

private final class VideoBlockView: BlockView, VisibleBoundsTrackingContainer {
  private struct PlaybackState {
    var eventGeneration = UUID()
    var hasStartedPlayback = false
  }

  private struct PendingSeek {
    let generation: UUID
    let origin: Int
    let target: Int

    func accepts(time: Int) -> Bool {
      if target < origin {
        return time <= target + VideoBlockView.seekTargetToleranceMs
      }
      return time >= target - VideoBlockView.seekTargetToleranceMs
    }
  }

  private static let seekTargetToleranceMs = 100
  private static let seekCompletionTimeout: TimeInterval = 2

  var layoutReporter: LayoutReporter?

  var state: VideoBlockViewState = .init(state: .playing) {
    didSet {
      guard oldValue != state else {
        return
      }
      playback.withLock { $0.eventGeneration = UUID() }
      switch state.state {
      case .playing:
        player?.play()
      case .paused:
        pendingSeek = nil
        player?.pause()
      }
    }
  }

  weak var observer: ElementStateObserver?
  var playerFactory: PlayerFactory?
  var effectiveBackgroundColor: UIColor?

  private var model: VideoBlockViewModel = .zero
  // Keep the holder that started the request when a new model supplies an equal holder.
  private var previewSource: ImageHolder?
  private var previewRequest: (id: UUID, cancellable: Cancellable?)?
  private var hasStartedPlayback: Bool { playback.withLock { $0.hasStartedPlayback } }
  private var playerSignal: Disposable?
  private var previousTime: Int = 0
  private var pendingSeek: PendingSeek?
  private let playback = AllocatedUnfairLock(initialState: PlaybackState())

  private lazy var player: Player? = {
    let player = playerFactory?.makePlayer(
      data: model.videoData,
      config: model.playbackConfig
    )

    playerSignal = player?.signal.addObserver { [weak self] event in
      guard let self else { return }
      let generation = self.playback.withLock {
        if case .play = event {
          $0.hasStartedPlayback = true
        }
        return $0.eventGeneration
      }

      let action = {
        switch event {
        case .play, .pause:
          if case .play = event, self.hasStartedPlayback {
            self.hidePreviewForPlayback()
          }
          // Actions belong to the block that received the player event.
          guard self.playback.withLock({ $0.eventGeneration == generation }) else {
            return
          }
        default:
          break
        }
        switch event {
        case let .currentTimeUpdate(time):
          if let pendingSeek = self.pendingSeek {
            guard pendingSeek.accepts(time: time) else { break }
            self.pendingSeek = nil
          }
          self.model.elapsedTime?.value = Int(time)
          self.previousTime = time
        case .end:
          self.pendingSeek = nil
          self.observer?.elementStateChanged(self.state, forPath: self.model.path)
          self.model.endActions.perform(sendingFrom: self)
        case .buffering:
          self.model.bufferingActions.perform(sendingFrom: self)
        case .pause:
          self.pendingSeek = nil
          self.observer?.elementStateChanged(
            VideoBlockViewState(state: .paused),
            forPath: self.model.path
          )
          self.model.pauseActions.perform(sendingFrom: self)
        case let .fatal(error):
          self.pendingSeek = nil
          self.model.errorReporter?(error)
          self.model.fatalActions.perform(sendingFrom: self)
        case .play:
          self.observer?.elementStateChanged(
            VideoBlockViewState(state: .playing),
            forPath: self.model.path
          )
          self.model.resumeActions.perform(sendingFrom: self)
        case let .durationUpdate(duration):
          self.model.duration?.value = duration
        }
      }

      if window == nil {
        onMainThread {
          action()
        }
      } else {
        onMainThreadAsync {
          action()
        }
      }
    }

    player.flatMap { videoView?.attach(player: $0) }

    return player
  }()

  private let preview = Lazy(getter: {
    let view = UIImageView(image: nil)
    view.clipsToBounds = true
    view.backgroundColor = .black
    return view
  })

  private lazy var videoView: PlayerView? = {
    let view = playerFactory?.makePlayerView()
    view.flatMap { addSubview($0) }
    return view
  }()

  var visibleBoundsTrackingSubviews: [VisibleBoundsTrackingView] {
    [videoView].compactMap { $0 }
  }

  init() {
    super.init(frame: .zero)

    preview.whenLoaded { [weak self] value in
      self?.videoView.map { $0.addSubview(value) }
    }
  }

  @available(*, unavailable)
  required init?(coder _: NSCoder) {
    fatalError("init(coder:) has not been implemented")
  }

  deinit {
    previewRequest?.cancellable?.cancel()
    player?.pause()
  }

  override func layoutSubviews() {
    super.layoutSubviews()
    layoutReporter?.willLayoutSubviews()
    videoView?.frame = bounds
    if preview.currentValue != nil {
      preview.value.frame = adjustPreviewFrame()
    }
    layoutReporter?.didLayoutSubviews()
  }

  func configure(with model: VideoBlockViewModel, state: VideoBlockViewState) {
    let oldValue = self.model
    let pathChanged = model.path != oldValue.path
    let videoDataChanged = !model.hasEqualVideoData(to: oldValue)
    let shouldResetPreview = videoDataChanged || (pathChanged && state.state == .paused)
    if pathChanged || videoDataChanged {
      playback.withLock {
        $0.eventGeneration = UUID()
        if shouldResetPreview {
          $0.hasStartedPlayback = false
        }
      }
    }
    self.model = model

    if model.scale != oldValue.scale {
      videoView?.set(scale: model.scale)
      if preview.currentValue != nil {
        preview.value.contentMode = model.scale.previewContentMode
      }
    }

    if videoDataChanged {
      pendingSeek = nil
      player?.set(
        data: model.videoData,
        config: model.playbackConfig
      )
    } else if model.playbackConfig.settings != oldValue.playbackConfig.settings {
      player?.configure(model.playbackConfig.settings)
    }

    if !compare(previewSource, model.preview) {
      requestPreview(from: model.preview)
    } else if shouldResetPreview, !hasStartedPlayback {
      if preview.currentValue?.image != nil {
        preview.currentValue?.isHidden = false
      } else if previewRequest == nil {
        requestPreview(from: previewSource)
      }
    }

    if let elapsedTime = model.elapsedTime?.value,
       elapsedTime != previousTime {
      let origin = previousTime
      previousTime = elapsedTime
      let generation = UUID()
      pendingSeek = PendingSeek(
        generation: generation,
        origin: origin,
        target: elapsedTime
      )
      player?.seek(to: CMTime(value: elapsedTime)) { [weak self] in
        onMainThread {
          guard let self, self.pendingSeek?.generation == generation else { return }
          self.pendingSeek = nil
        }
      }
      DispatchQueue.main.asyncAfter(deadline: .now() + Self.seekCompletionTimeout) { [weak self] in
        guard let self, self.pendingSeek?.generation == generation else { return }
        self.pendingSeek = nil
      }
    }
  }

  private func hidePreviewForPlayback() {
    preview.currentValue?.isHidden = true
    cancelPreviewRequest()
  }

  private func cancelPreviewRequest() {
    let request = previewRequest
    previewRequest = nil
    request?.cancellable?.cancel()
  }

  private func requestPreview(from source: ImageHolder?) {
    cancelPreviewRequest()
    previewSource = source
    preview.currentValue?.isHidden = true
    preview.currentValue?.image = nil
    guard let source, !hasStartedPlayback else { return }

    let requestID = UUID()
    previewRequest = (requestID, nil)
    let cancellable = source.requestImageWithCompletion { [weak self] image in
      guard let self, self.previewRequest?.id == requestID else { return }
      if self.hasStartedPlayback {
        self.hidePreviewForPlayback()
        return
      }
      guard let image else { return }
      let view = self.preview.value
      view.image = image
      view.contentMode = self.model.scale.previewContentMode
      view.frame = self.adjustPreviewFrame()
      view.isHidden = false
    }
    if previewRequest?.id == requestID {
      previewRequest?.cancellable = cancellable
    } else {
      cancellable?.cancel()
    }
  }

  private func adjustPreviewFrame() -> CGRect {
    guard model.scale == .fit,
          let videoView,
          let videoRatio = videoView.videoRatio else {
      return videoView?.frame ?? .zero
    }

    let containerSize = videoView.bounds.size
    let containerRatio = containerSize.width / containerSize.height

    if videoRatio > containerRatio {
      let height = containerSize.width / videoRatio
      let yOffset = (containerSize.height - height) / 2.0
      return CGRect(
        x: 0.0,
        y: yOffset,
        width: containerSize.width,
        height: height
      )
    } else {
      let width = containerSize.height * videoRatio
      let xOffset = (containerSize.width - width) / 2.0
      return CGRect(
        x: xOffset,
        y: 0.0,
        width: width,
        height: containerSize.height
      )
    }
  }
}

extension VideoBlockViewModel {
  fileprivate static let zero: Self = VideoBlockViewModel(
    videoData: VideoData(videos: []),
    playbackConfig: .default,
    path: .init("video")
  )

  fileprivate func hasEqualVideoData(to other: Self) -> Bool {
    videoData == other.videoData &&
      playbackConfig.settings.settingsPayload
      .isEqual(to: other.playbackConfig.settings.settingsPayload)
  }
}

extension CGSize {
  fileprivate var area: CGFloat {
    width * height
  }
}

extension [String: Any] {
  fileprivate func isEqual(to other: [String: Any]) -> Bool {
    NSDictionary(dictionary: self).isEqual(to: other)
  }
}

extension VideoScale {
  fileprivate var previewContentMode: UIView.ContentMode {
    switch self {
    case .fill: .scaleAspectFill
    case .fit: .scaleAspectFit
    case .noScale: .center
    }
  }
}
#endif
