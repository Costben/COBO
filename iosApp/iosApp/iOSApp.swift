import UIKit
import AVFAudio
import AVFoundation
import shared

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback, options: [])
        return true
    }

    func application(
        _ application: UIApplication,
        supportedInterfaceOrientationsFor window: UIWindow?
    ) -> UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .pad ? .all : .allButUpsideDown
    }

    func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        let config = UISceneConfiguration(name: nil, sessionRole: connectingSceneSession.role)
        config.delegateClass = SceneDelegate.self
        return config
    }
}

final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        guard let windowScene = scene as? UIWindowScene else { return }
        if let url = connectionOptions.urlContexts.first?.url {
            MainViewControllerKt.handleIncomingUrl(url: url.absoluteString)
        }
        if let shortcutItem = connectionOptions.shortcutItem {
            _ = MainViewControllerKt.handleShortcutAction(type: shortcutItem.type)
        }
        let window = UIWindow(windowScene: windowScene)
        window.rootViewController = CoboRootViewController()
        self.window = window
        window.makeKeyAndVisible()
    }

    func scene(_ scene: UIScene, openURLContexts URLContexts: Set<UIOpenURLContext>) {
        if let url = URLContexts.first?.url {
            MainViewControllerKt.handleIncomingUrl(url: url.absoluteString)
        }
    }

    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor shortcutItem: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        completionHandler(MainViewControllerKt.handleShortcutAction(type: shortcutItem.type))
    }
}

/// 转场期间承载正在播放的 AVPlayerLayer，使画面尺寸随 UIViewPropertyAnimator 同步平滑插值。
private final class TransitionPlayerHostView: UIView {
    private weak var borrowedLayer: AVPlayerLayer?

    init(playerLayer: AVPlayerLayer?) {
        self.borrowedLayer = playerLayer
        super.init(frame: .zero)
        backgroundColor = .clear
        isOpaque = false
        clipsToBounds = true
        isUserInteractionEnabled = false
        if let playerLayer {
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            playerLayer.transform = CATransform3DIdentity
            layer.addSublayer(playerLayer)
            CATransaction.commit()
        }
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard let playerLayer = borrowedLayer else { return }
        if let animation = layer.animation(forKey: "bounds.size") {
            CATransaction.begin()
            CATransaction.setAnimationDuration(animation.duration)
            CATransaction.setAnimationTimingFunction(animation.timingFunction)
            playerLayer.frame = bounds
            CATransaction.commit()
        } else {
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            playerLayer.frame = bounds
            CATransaction.commit()
        }
    }
}

/// 横屏全屏独立控制器：通过 modalPresentationStyle = .fullScreen 与自定义转场接管 iPhone 真横屏旋转动画。
private final class CoboLandscapeViewController: UIViewController {
    var targetOrientationMask: UIInterfaceOrientationMask
    var preferredOrientation: UIInterfaceOrientation
    var systemBarsVisible: Bool
    var statusBarDarkIcons: Bool?

    private var flip180Token: Int = 0
    private var didAnimateNativeFlip: Bool = false
    private weak var flipBackdropView: UIView?
    private weak var flipPlayerHost: TransitionPlayerHostView?
    private var flipAnimator: UIViewPropertyAnimator?
    private var flipSceneObservation: NSKeyValueObservation?

    init(
        targetOrientationMask: UIInterfaceOrientationMask,
        preferredOrientation: UIInterfaceOrientation,
        systemBarsVisible: Bool,
        statusBarDarkIcons: Bool?
    ) {
        self.targetOrientationMask = targetOrientationMask
        self.preferredOrientation = preferredOrientation
        self.systemBarsVisible = systemBarsVisible
        self.statusBarDarkIcons = statusBarDarkIcons
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
    }

    override func viewSafeAreaInsetsDidChange() {
        super.viewSafeAreaInsetsDidChange()
        NotificationCenter.default.post(name: Notification.Name("CoboSafeAreaChanged"), object: nil)
    }

    override func viewWillTransition(to size: CGSize, with coordinator: UIViewControllerTransitionCoordinator) {
        super.viewWillTransition(to: size, with: coordinator)
        if coordinator.isAnimated && coordinator.transitionDuration > 0.05 && flipBackdropView != nil {
            didAnimateNativeFlip = true
            cleanupFlip180()
        }
    }

    func performFlip180(to nextMask: UIInterfaceOrientationMask, in windowScene: UIWindowScene) {
        flipAnimator?.stopAnimation(true)
        cleanupFlip180()

        targetOrientationMask = nextMask
        preferredOrientation = nextMask == .landscapeLeft ? .landscapeLeft : .landscapeRight
        setNeedsUpdateOfSupportedInterfaceOrientations()

        let backdrop = UIView(frame: view.bounds)
        backdrop.backgroundColor = .black
        backdrop.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(backdrop)
        flipBackdropView = backdrop

        let borrowedLayer = IosFullscreenTransitionBridge.shared.borrowPlayerLayer()
        let host = TransitionPlayerHostView(playerLayer: borrowedLayer)
        host.frame = view.bounds
        view.addSubview(host)
        host.layoutIfNeeded()
        flipPlayerHost = host

        didAnimateNativeFlip = false
        flip180Token &+= 1
        let token = flip180Token
        let expectedOrientation: UIInterfaceOrientation = nextMask == .landscapeLeft ? .landscapeLeft : .landscapeRight

        func startFallbackSpinIfNeeded() {
            guard self.flip180Token == token, self.flipAnimator == nil else { return }
            self.flipSceneObservation?.invalidate()
            self.flipSceneObservation = nil
            if self.didAnimateNativeFlip {
                self.cleanupFlip180()
                return
            }
            UIView.performWithoutAnimation {
                host.transform = CGAffineTransform(rotationAngle: .pi)
            }
            let animator = UIViewPropertyAnimator(duration: 0.36, dampingRatio: 0.90) {
                host.transform = .identity
            }
            animator.addCompletion { [weak self] _ in
                guard let self, self.flip180Token == token else { return }
                self.cleanupFlip180()
            }
            self.flipAnimator = animator
            animator.startAnimation()
        }

        flipSceneObservation = windowScene.observe(\.effectiveGeometry, options: [.new]) { [weak self] scene, _ in
            guard scene.effectiveGeometry.interfaceOrientation == expectedOrientation else { return }
            if Thread.isMainThread {
                startFallbackSpinIfNeeded()
            } else {
                DispatchQueue.main.async {
                    startFallbackSpinIfNeeded()
                }
            }
        }

        windowScene.requestGeometryUpdate(.iOS(interfaceOrientations: nextMask))

        DispatchQueue.main.asyncAfter(deadline: .now() + 0.08) {
            startFallbackSpinIfNeeded()
        }
    }

    private func cleanupFlip180() {
        flipSceneObservation?.invalidate()
        flipSceneObservation = nil
        flipAnimator = nil
        IosFullscreenTransitionBridge.shared.restorePlayerLayer()
        flipPlayerHost?.removeFromSuperview()
        flipPlayerHost = nil
        flipBackdropView?.removeFromSuperview()
        flipBackdropView = nil
    }

    override var shouldAutorotate: Bool {
        true
    }

    override var supportedInterfaceOrientations: UIInterfaceOrientationMask {
        targetOrientationMask
    }

    override var preferredInterfaceOrientationForPresentation: UIInterfaceOrientation {
        preferredOrientation
    }

    override var prefersStatusBarHidden: Bool {
        !systemBarsVisible
    }

    override var prefersHomeIndicatorAutoHidden: Bool {
        !systemBarsVisible
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        switch statusBarDarkIcons {
        case true: return .darkContent
        case false: return .lightContent
        default: return .default
        }
    }

    override var preferredStatusBarUpdateAnimation: UIStatusBarAnimation {
        .fade
    }
}

/// iOS 无缝横竖屏转场协调器：直接借用实时 AVPlayerLayer 在目标屏幕方向坐标系内做旋转缩放动画。
private final class CoboOrientationTransition: NSObject, UIViewControllerTransitioningDelegate, UIViewControllerAnimatedTransitioning {
    weak var rootVC: CoboRootViewController?
    weak var landscapeVC: CoboLandscapeViewController?
    var fromOrientation: UIInterfaceOrientation = .portrait
    var toOrientation: UIInterfaceOrientation = .landscapeRight
    var portraitPlayerFrameInRoot: CGRect = .zero
    var portraitRootSize: CGSize = .zero
    var shouldRotateOnPresent: Bool = true
    var shouldRotateOnDismiss: Bool = true
    var onDidEnter: (() -> Void)?
    var onDidExit: (() -> Void)?

    private var isPresenting = true
    private var sceneObservation: NSKeyValueObservation?
    private var fallbackWorkItem: DispatchWorkItem?
    private weak var observedWindowScene: UIWindowScene?
    private var pendingExpectedOrientation: UIInterfaceOrientation = .unknown
    private var pendingCompletion: (() -> Void)?

    func animationController(
        forPresented presented: UIViewController,
        presenting: UIViewController,
        source: UIViewController
    ) -> UIViewControllerAnimatedTransitioning? {
        isPresenting = true
        return self
    }

    func animationController(forDismissed dismissed: UIViewController) -> UIViewControllerAnimatedTransitioning? {
        isPresenting = false
        return self
    }

    func transitionDuration(using transitionContext: UIViewControllerContextTransitioning?) -> TimeInterval {
        0.36
    }

    func animateTransition(using transitionContext: UIViewControllerContextTransitioning) {
        if isPresenting {
            animatePresent(using: transitionContext)
        } else {
            animateDismiss(using: transitionContext)
        }
    }

    private func animatePresent(using transitionContext: UIViewControllerContextTransitioning) {
        guard
            let rootVC,
            let landscapeVC,
            let toView = transitionContext.view(forKey: .to)
        else {
            transitionContext.completeTransition(false)
            return
        }

        let containerView = transitionContext.containerView
        containerView.backgroundColor = .black
        toView.frame = transitionContext.finalFrame(for: landscapeVC)
        containerView.addSubview(toView)

        rootVC.attachCompose(to: landscapeVC)
        toView.layoutIfNeeded()

        let backdropView = UIView(frame: containerView.bounds)
        backdropView.backgroundColor = .black
        containerView.addSubview(backdropView)

        let rotAngle = shouldRotateOnPresent ? rotationAngle(from: fromOrientation, to: toOrientation) : 0
        let rootSize = portraitRootSize.width > 1 && portraitRootSize.height > 1
            ? portraitRootSize
            : CGSize(
                width: min(containerView.bounds.width, containerView.bounds.height),
                height: max(containerView.bounds.width, containerView.bounds.height)
            )

        let holder = UIView()
        holder.bounds = CGRect(origin: .zero, size: rootSize)
        holder.center = CGPoint(x: containerView.bounds.midX, y: containerView.bounds.midY)
        holder.transform = CGAffineTransform(rotationAngle: -rotAngle)
        containerView.addSubview(holder)

        let borrowedLayer = IosFullscreenTransitionBridge.shared.borrowPlayerLayer()
        let playerHost = TransitionPlayerHostView(playerLayer: borrowedLayer)
        let startRectInHolder = portraitPlayerFrameInRoot.width > 1 && portraitPlayerFrameInRoot.height > 1
            ? portraitPlayerFrameInRoot
            : CGRect(origin: .zero, size: rootSize)
        let startFrameInContainer = holder.convert(startRectInHolder, to: containerView)
        let targetFrameInContainer = containerView.bounds

        playerHost.bounds = CGRect(origin: .zero, size: startRectInHolder.size)
        playerHost.center = CGPoint(x: startFrameInContainer.midX, y: startFrameInContainer.midY)
        playerHost.transform = CGAffineTransform(rotationAngle: -rotAngle)
        containerView.addSubview(playerHost)
        playerHost.layoutIfNeeded()

        let animator = UIViewPropertyAnimator(duration: 0.36, dampingRatio: 0.90) {
            playerHost.bounds = CGRect(origin: .zero, size: targetFrameInContainer.size)
            playerHost.center = CGPoint(x: targetFrameInContainer.midX, y: targetFrameInContainer.midY)
            playerHost.transform = .identity
            playerHost.layoutIfNeeded()
        }
        animator.addCompletion { [weak self] finalPosition in
            IosFullscreenTransitionBridge.shared.restorePlayerLayer()
            playerHost.removeFromSuperview()
            holder.removeFromSuperview()
            backdropView.removeFromSuperview()

            let success = finalPosition == .end && !transitionContext.transitionWasCancelled
            transitionContext.completeTransition(success)
            guard success else { return }

            let expected = self?.toOrientation ?? .landscapeRight
            let shouldRotate = self?.shouldRotateOnPresent ?? false
            self?.waitForExpectedOrientation(expected: expected, viewController: landscapeVC, shouldRotate: shouldRotate) {
                self?.onDidEnter?()
            }
        }
        animator.startAnimation()
    }

    private func animateDismiss(using transitionContext: UIViewControllerContextTransitioning) {
        guard
            let rootVC,
            let fromView = transitionContext.view(forKey: .from),
            let toView = transitionContext.view(forKey: .to)
        else {
            transitionContext.completeTransition(false)
            return
        }

        let containerView = transitionContext.containerView
        containerView.backgroundColor = .black

        let fromSnapshot = fromView.snapshotView(afterScreenUpdates: false)
        let borrowedLayer = IosFullscreenTransitionBridge.shared.borrowPlayerLayer()
        let fromSizeInLandscape = fromView.bounds.size
        let startFrameInContainer = containerView.convert(fromView.bounds, from: fromView)

        let backdropView = UIView(frame: containerView.bounds)
        backdropView.backgroundColor = .black
        containerView.addSubview(backdropView)

        toView.frame = transitionContext.finalFrame(for: rootVC)
        containerView.addSubview(toView)
        rootVC.attachCompose(to: rootVC)
        toView.layoutIfNeeded()
        fromView.alpha = 0

        let targetFrame = portraitPlayerFrameInRoot.width > 1 && portraitPlayerFrameInRoot.height > 1
            ? portraitPlayerFrameInRoot
            : toView.bounds

        toView.alpha = 0
        let rotAngle = shouldRotateOnDismiss ? rotationAngle(from: fromOrientation, to: toOrientation) : 0

        if let borrowedLayer {
            let playerHost = TransitionPlayerHostView(playerLayer: borrowedLayer)
            playerHost.bounds = CGRect(origin: .zero, size: fromSizeInLandscape)
            playerHost.center = CGPoint(x: startFrameInContainer.midX, y: startFrameInContainer.midY)
            playerHost.transform = CGAffineTransform(rotationAngle: rotAngle)
            containerView.addSubview(playerHost)
            playerHost.layoutIfNeeded()

            let animator = UIViewPropertyAnimator(duration: 0.36, dampingRatio: 0.90) {
                playerHost.bounds = CGRect(origin: .zero, size: targetFrame.size)
                playerHost.center = CGPoint(x: targetFrame.midX, y: targetFrame.midY)
                playerHost.transform = .identity
                playerHost.layoutIfNeeded()
            }
            UIView.animate(withDuration: 0.24, delay: 0.06, options: [.curveEaseOut, .allowUserInteraction]) {
                toView.alpha = 1
            }
            animator.addCompletion { [weak self] finalPosition in
                IosFullscreenTransitionBridge.shared.restorePlayerLayer()
                toView.alpha = 1
                playerHost.removeFromSuperview()
                backdropView.removeFromSuperview()
                fromView.alpha = 1

                let success = finalPosition == .end && !transitionContext.transitionWasCancelled
                transitionContext.completeTransition(success)
                guard success else { return }

                let shouldRotate = self?.shouldRotateOnDismiss ?? false
                let expected = shouldRotate ? (self?.fromOrientation ?? .portrait) : (self?.toOrientation ?? .landscapeRight)
                self?.waitForExpectedOrientation(expected: expected, viewController: rootVC, shouldRotate: shouldRotate) {
                    self?.onDidExit?()
                }
            }
            animator.startAnimation()
        } else {
            if let fromSnapshot {
                fromSnapshot.bounds = CGRect(origin: .zero, size: fromSizeInLandscape)
                fromSnapshot.center = CGPoint(x: startFrameInContainer.midX, y: startFrameInContainer.midY)
                fromSnapshot.transform = CGAffineTransform(rotationAngle: rotAngle)
                containerView.addSubview(fromSnapshot)
            }
            let animator = UIViewPropertyAnimator(duration: 0.32, dampingRatio: 0.92) {
                backdropView.alpha = 0
                toView.alpha = 1
                if let fromSnapshot {
                    fromSnapshot.bounds = CGRect(origin: .zero, size: targetFrame.size)
                    fromSnapshot.center = CGPoint(x: targetFrame.midX, y: targetFrame.midY)
                    fromSnapshot.transform = .identity
                    fromSnapshot.alpha = 0
                }
            }
            animator.addCompletion { [weak self] finalPosition in
                toView.alpha = 1
                fromSnapshot?.removeFromSuperview()
                backdropView.removeFromSuperview()
                fromView.alpha = 1

                let success = finalPosition == .end && !transitionContext.transitionWasCancelled
                transitionContext.completeTransition(success)
                guard success else { return }

                let shouldRotate = self?.shouldRotateOnDismiss ?? false
                let expected = shouldRotate ? (self?.fromOrientation ?? .portrait) : (self?.toOrientation ?? .landscapeRight)
                self?.waitForExpectedOrientation(expected: expected, viewController: rootVC, shouldRotate: shouldRotate) {
                    self?.onDidExit?()
                }
            }
            animator.startAnimation()
        }
    }

    private func waitForExpectedOrientation(
        expected: UIInterfaceOrientation,
        viewController: UIViewController,
        shouldRotate: Bool,
        completion: @escaping () -> Void
    ) {
        stopObserving()
        guard shouldRotate, expected != .unknown, let windowScene = viewController.view.window?.windowScene else {
            completion()
            return
        }
        if currentOrientation(windowScene: windowScene) == expected {
            completion()
            return
        }
        viewController.setNeedsUpdateOfSupportedInterfaceOrientations()
        if currentOrientation(windowScene: windowScene) == expected {
            completion()
            return
        }

        observedWindowScene = windowScene
        pendingExpectedOrientation = expected
        pendingCompletion = completion

        sceneObservation = windowScene.observe(\.effectiveGeometry, options: [.new]) { [weak self] _, _ in
            DispatchQueue.main.async {
                self?.checkObservedOrientation()
            }
        }
        let fallback = DispatchWorkItem { [weak self] in
            self?.finishOrientationWait()
        }
        fallbackWorkItem = fallback
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.25, execute: fallback)
    }

    private func checkObservedOrientation() {
        guard let windowScene = observedWindowScene else { return }
        if currentOrientation(windowScene: windowScene) == pendingExpectedOrientation {
            finishOrientationWait()
        }
    }

    private func finishOrientationWait() {
        let completion = pendingCompletion
        stopObserving()
        completion?()
    }

    func stopObserving() {
        sceneObservation?.invalidate()
        sceneObservation = nil
        fallbackWorkItem?.cancel()
        fallbackWorkItem = nil
        observedWindowScene = nil
        pendingCompletion = nil
    }

    private func currentOrientation(windowScene: UIWindowScene) -> UIInterfaceOrientation {
        windowScene.effectiveGeometry.interfaceOrientation
    }

    private func rotationAngle(from: UIInterfaceOrientation, to: UIInterfaceOrientation) -> CGFloat {
        var delta = angle(for: to) - angle(for: from)
        if delta > .pi { delta -= 2 * .pi }
        if delta < -.pi { delta += 2 * .pi }
        return delta
    }

    private func angle(for orientation: UIInterfaceOrientation) -> CGFloat {
        switch orientation {
        case .portrait: return 0
        case .landscapeRight: return .pi / 2
        case .landscapeLeft: return -.pi / 2
        case .portraitUpsideDown: return .pi
        default: return 0
        }
    }
}

final class CoboRootViewController: UIViewController {
    private let composeVC = MainViewControllerKt.MainViewController()
    private var orientationMask: UIInterfaceOrientationMask = .portrait
    private var forcePortraitDuringDismiss = false
    private var systemBarsVisible: Bool = true
    private var statusBarDarkIcons: Bool? = nil

    private var landscapeVC: CoboLandscapeViewController?
    private var orientationTransition: CoboOrientationTransition?
    private var isTransitioning = false
    private var pendingOrientationMask: UIInterfaceOrientationMask?
    private var lastReportedSafeArea: UIEdgeInsets = .zero
    private var lastReportedGeometryKey: String = ""
    // 借助 iOS 26+ containerConcentric 读取非对称物理四角圆角（如 iPhone Duo 折叠态左铰链小圆角 / 右外缘大圆角）（C1）。
    private let cornerProbeView: UIView = {
        let v = UIView(frame: .zero)
        v.isUserInteractionEnabled = false
        v.backgroundColor = .clear
        v.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        if #available(iOS 26.0, *) {
            v.cornerConfiguration = .corners(radius: .containerConcentric(minimum: 0))
        }
        return v
    }()

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        cornerProbeView.frame = view.bounds
        view.insertSubview(cornerProbeView, at: 0)
        UIDevice.current.beginGeneratingDeviceOrientationNotifications()
        attachCompose(to: self)

        let nc = NotificationCenter.default
        nc.addObserver(
            self,
            selector: #selector(handleOrientationChanged(_:)),
            name: Notification.Name("CoboOrientationChanged"),
            object: nil
        )
        nc.addObserver(
            self,
            selector: #selector(handleSystemBarsChanged(_:)),
            name: Notification.Name("CoboSystemBarsChanged"),
            object: nil
        )
        nc.addObserver(
            self,
            selector: #selector(handleStatusBarStyleChanged(_:)),
            name: Notification.Name("CoboStatusBarStyleChanged"),
            object: nil
        )
        if #available(iOS 27.1, *) {
            registerForTraitChanges(UITraitCollection.systemTraitsAffectingVerticalBarEdge) { (vc: CoboRootViewController, _) in
                vc.notifySafeAreaIfChanged(force: true)
            }
        }
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        notifySafeAreaIfChanged(force: true)
    }

    deinit {
        orientationTransition?.stopObserving()
        NotificationCenter.default.removeObserver(self)
    }

    override func viewSafeAreaInsetsDidChange() {
        super.viewSafeAreaInsetsDidChange()
        notifySafeAreaIfChanged(force: true)
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        notifySafeAreaIfChanged(force: false)
    }

    override func viewWillTransition(to size: CGSize, with coordinator: UIViewControllerTransitionCoordinator) {
        super.viewWillTransition(to: size, with: coordinator)
        coordinator.animate(alongsideTransition: nil) { [weak self] _ in
            self?.notifySafeAreaIfChanged(force: true)
        }
    }

    private func notifySafeAreaIfChanged(force: Bool) {
        let current = view.window?.safeAreaInsets ?? view.safeAreaInsets
        var edgeCode: Int32 = 0
        var occEncoded = ""
        var divEncoded = ""
        if #available(iOS 27.1, *) {
            switch traitCollection.verticalBarEdge {
            case .leading: edgeCode = 1
            case .trailing: edgeCode = 2
            default: edgeCode = 0
            }
            let coordView: UIView = view.window ?? view
            occEncoded = coordView.reservedRegions(kind: .occlusion)
                .map { region in
                    let f = region.frame
                    return "\(f.minX),\(f.minY),\(f.maxX),\(f.maxY),\(region.isActive ? 1 : 0)"
                }
                .joined(separator: ";")
            divEncoded = coordView.reservedRegions(kind: .division)
                .map { region in
                    let f = region.frame
                    return "\(f.minX),\(f.minY),\(f.maxX),\(f.maxY),\(region.isActive ? 1 : 0)"
                }
                .joined(separator: ";")
        }
        var cTL: CGFloat = 0
        var cTR: CGFloat = 0
        var cBL: CGFloat = 0
        var cBR: CGFloat = 0
        if #available(iOS 26.0, *) {
            if cornerProbeView.frame != view.bounds {
                cornerProbeView.frame = view.bounds
            }
            cTL = max(0, cornerProbeView.effectiveRadius(corner: .topLeft))
            cTR = max(0, cornerProbeView.effectiveRadius(corner: .topRight))
            cBL = max(0, cornerProbeView.effectiveRadius(corner: .bottomLeft))
            cBR = max(0, cornerProbeView.effectiveRadius(corner: .bottomRight))
        }
        let key = "\(current.left)|\(current.top)|\(current.right)|\(current.bottom)|\(edgeCode)|\(occEncoded)|\(divEncoded)|\(cTL),\(cTR),\(cBL),\(cBR)"
        if force || current != lastReportedSafeArea || key != lastReportedGeometryKey {
            lastReportedSafeArea = current
            lastReportedGeometryKey = key
            MainViewControllerKt.updateDuoWindowGeometry(
                safeLeft: Double(current.left),
                safeTop: Double(current.top),
                safeRight: Double(current.right),
                safeBottom: Double(current.bottom),
                verticalBarEdge: edgeCode,
                occlusionsEncoded: occEncoded,
                divisionsEncoded: divEncoded,
                cornerTopLeft: Double(cTL),
                cornerTopRight: Double(cTR),
                cornerBottomLeft: Double(cBL),
                cornerBottomRight: Double(cBR)
            )
            NotificationCenter.default.post(name: Notification.Name("CoboSafeAreaChanged"), object: nil)
        }
    }

    func attachCompose(to hostVC: UIViewController) {
        if composeVC.parent === hostVC {
            composeVC.view.frame = hostVC.view.bounds
            return
        }
        composeVC.willMove(toParent: nil)
        composeVC.view.removeFromSuperview()
        composeVC.removeFromParent()
        hostVC.addChild(composeVC)
        composeVC.view.frame = hostVC.view.bounds
        composeVC.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        hostVC.view.insertSubview(composeVC.view, at: 0)
        composeVC.didMove(toParent: hostVC)
    }

    override var shouldAutorotate: Bool {
        true
    }

    override var supportedInterfaceOrientations: UIInterfaceOrientationMask {
        forcePortraitDuringDismiss ? .portrait : orientationMask
    }

    override var prefersStatusBarHidden: Bool {
        !systemBarsVisible || landscapeVC != nil
    }

    override var prefersHomeIndicatorAutoHidden: Bool {
        !systemBarsVisible || landscapeVC != nil
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        switch statusBarDarkIcons {
        case true: return .darkContent
        case false: return .lightContent
        default: return .default
        }
    }

    override var preferredStatusBarUpdateAnimation: UIStatusBarAnimation {
        .fade
    }

    @objc private func handleOrientationChanged(_ note: Notification) {
        guard let rawMask = (note.userInfo?["mask"] as? NSNumber)?.uintValue else { return }
        applyOrientationMask(UIInterfaceOrientationMask(rawValue: rawMask))
    }

    private func applyOrientationMask(_ nextMask: UIInterfaceOrientationMask) {
        if isTransitioning {
            pendingOrientationMask = nextMask
            return
        }
        if let activeLandscapeVC = landscapeVC {
            if isSingleLandscapeMask(nextMask) {
                if activeLandscapeVC.targetOrientationMask != nextMask {
                    if let windowScene = activeLandscapeVC.view.window?.windowScene {
                        let currentBit = orientationBit(for: windowScene.effectiveGeometry.interfaceOrientation)
                        if !nextMask.contains(currentBit) {
                            activeLandscapeVC.performFlip180(to: nextMask, in: windowScene)
                        } else {
                            activeLandscapeVC.targetOrientationMask = nextMask
                            activeLandscapeVC.preferredOrientation = preferredInterfaceOrientation(for: nextMask)
                            activeLandscapeVC.setNeedsUpdateOfSupportedInterfaceOrientations()
                        }
                    } else {
                        activeLandscapeVC.targetOrientationMask = nextMask
                        activeLandscapeVC.preferredOrientation = preferredInterfaceOrientation(for: nextMask)
                        activeLandscapeVC.setNeedsUpdateOfSupportedInterfaceOrientations()
                    }
                }
            } else {
                exitLandscapeFullscreen(nextNonFullscreenMask: nextMask, activeLandscapeVC: activeLandscapeVC)
            }
            return
        }

        if let windowScene = view.window?.windowScene {
            let currentOrientation = windowScene.effectiveGeometry.interfaceOrientation
            let canPresentCustomLandscape = UIDevice.current.userInterfaceIdiom != .pad
                && !currentOrientation.isLandscape
                && isSingleLandscapeMask(nextMask)
                && IosFullscreenTransitionBridge.shared.activePlayerView() != nil
                && presentedViewController == nil
            if canPresentCustomLandscape {
                enterLandscapeFullscreen(targetMask: nextMask, fromOrientation: currentOrientation)
                return
            }

            if UIDevice.current.userInterfaceIdiom != .pad
                && currentOrientation.isLandscape
                && !isSingleLandscapeMask(nextMask)
                && nextMask != .portrait
                && !UIDevice.current.orientation.isLandscape {
                orientationMask = .portrait
                setNeedsUpdateOfSupportedInterfaceOrientations()
                windowScene.requestGeometryUpdate(.iOS(interfaceOrientations: .portrait))
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { [weak self] in
                    guard let self, self.landscapeVC == nil, !self.isTransitioning,
                          self.orientationMask == .portrait else { return }
                    self.orientationMask = nextMask
                    self.setNeedsUpdateOfSupportedInterfaceOrientations()
                }
                return
            }
        }

        let maskChanged = orientationMask != nextMask
        if maskChanged {
            orientationMask = nextMask
            setNeedsUpdateOfSupportedInterfaceOrientations()
        }
        if let windowScene = view.window?.windowScene {
            let currentBit = orientationBit(for: windowScene.effectiveGeometry.interfaceOrientation)
            if !nextMask.contains(currentBit) {
                windowScene.requestGeometryUpdate(.iOS(interfaceOrientations: nextMask))
            }
        }
    }

    private func enterLandscapeFullscreen(
        targetMask: UIInterfaceOrientationMask,
        fromOrientation: UIInterfaceOrientation
    ) {
        guard let playerView = IosFullscreenTransitionBridge.shared.activePlayerView(),
              let window = view.window else {
            return
        }
        let targetOrientation = preferredInterfaceOrientation(for: targetMask)
        let playerFrame = playerView.convert(playerView.bounds, to: window)

        let nextLandscapeVC = CoboLandscapeViewController(
            targetOrientationMask: targetMask,
            preferredOrientation: targetOrientation,
            systemBarsVisible: systemBarsVisible,
            statusBarDarkIcons: statusBarDarkIcons
        )
        let coordinator = CoboOrientationTransition()
        coordinator.rootVC = self
        coordinator.landscapeVC = nextLandscapeVC
        coordinator.fromOrientation = fromOrientation
        coordinator.toOrientation = targetOrientation
        coordinator.portraitPlayerFrameInRoot = playerFrame
        coordinator.portraitRootSize = view.bounds.size
        coordinator.shouldRotateOnPresent = true
        coordinator.onDidEnter = { [weak self] in
            self?.isTransitioning = false
            self?.flushPendingOrientationMask()
        }

        isTransitioning = true
        landscapeVC = nextLandscapeVC
        orientationTransition = coordinator
        nextLandscapeVC.modalPresentationStyle = .fullScreen
        nextLandscapeVC.transitioningDelegate = coordinator
        present(nextLandscapeVC, animated: true)
    }

    private func exitLandscapeFullscreen(
        nextNonFullscreenMask: UIInterfaceOrientationMask,
        activeLandscapeVC: CoboLandscapeViewController
    ) {
        let shouldRotateBack = nextNonFullscreenMask == .portrait || !UIDevice.current.orientation.isLandscape
        orientationMask = nextNonFullscreenMask
        forcePortraitDuringDismiss = shouldRotateBack && nextNonFullscreenMask != .portrait

        let coordinator = orientationTransition ?? CoboOrientationTransition()
        coordinator.rootVC = self
        coordinator.landscapeVC = activeLandscapeVC
        if let windowScene = activeLandscapeVC.view.window?.windowScene {
            let currentLandscape = windowScene.effectiveGeometry.interfaceOrientation
            if currentLandscape.isLandscape {
                coordinator.toOrientation = currentLandscape
            }
        }
        coordinator.shouldRotateOnDismiss = shouldRotateBack
        coordinator.onDidExit = { [weak self] in
            guard let self else { return }
            self.forcePortraitDuringDismiss = false
            self.landscapeVC = nil
            self.orientationTransition = nil
            self.isTransitioning = false
            self.setNeedsUpdateOfSupportedInterfaceOrientations()
            if let windowScene = self.view.window?.windowScene {
                let currentBit = self.orientationBit(for: windowScene.effectiveGeometry.interfaceOrientation)
                if !self.orientationMask.contains(currentBit) {
                    windowScene.requestGeometryUpdate(.iOS(interfaceOrientations: self.orientationMask))
                }
            }
            UIView.animate(withDuration: 0.2) {
                self.setNeedsStatusBarAppearanceUpdate()
            }
            self.setNeedsUpdateOfHomeIndicatorAutoHidden()
            self.flushPendingOrientationMask()
        }

        isTransitioning = true
        orientationTransition = coordinator
        if activeLandscapeVC.transitioningDelegate == nil {
            activeLandscapeVC.transitioningDelegate = coordinator
        }
        activeLandscapeVC.dismiss(animated: true)
    }

    private func flushPendingOrientationMask() {
        guard let pending = pendingOrientationMask else { return }
        pendingOrientationMask = nil
        applyOrientationMask(pending)
    }

    private func isSingleLandscapeMask(_ mask: UIInterfaceOrientationMask) -> Bool {
        mask == .landscapeRight || mask == .landscapeLeft || mask == .landscape
    }

    private func preferredInterfaceOrientation(for mask: UIInterfaceOrientationMask) -> UIInterfaceOrientation {
        if mask == .landscapeLeft { return .landscapeLeft }
        if mask == .landscapeRight { return .landscapeRight }
        return .landscapeRight
    }

    private func orientationBit(for orientation: UIInterfaceOrientation) -> UIInterfaceOrientationMask {
        switch orientation {
        case .portrait: return .portrait
        case .portraitUpsideDown: return .portraitUpsideDown
        case .landscapeLeft: return .landscapeLeft
        case .landscapeRight: return .landscapeRight
        default: return []
        }
    }

    @objc private func handleSystemBarsChanged(_ note: Notification) {
        guard let visible = (note.userInfo?["visible"] as? NSNumber)?.boolValue else { return }
        if let activeLandscapeVC = landscapeVC, activeLandscapeVC.systemBarsVisible != visible {
            activeLandscapeVC.systemBarsVisible = visible
            UIView.animate(withDuration: 0.2) {
                activeLandscapeVC.setNeedsStatusBarAppearanceUpdate()
            }
            activeLandscapeVC.setNeedsUpdateOfHomeIndicatorAutoHidden()
        }
        if systemBarsVisible != visible {
            systemBarsVisible = visible
            UIView.animate(withDuration: 0.2) {
                self.setNeedsStatusBarAppearanceUpdate()
            }
            setNeedsUpdateOfHomeIndicatorAutoHidden()
        }
    }

    @objc private func handleStatusBarStyleChanged(_ note: Notification) {
        guard let raw = (note.userInfo?["darkIcons"] as? NSNumber)?.intValue else { return }
        let next: Bool? = switch raw {
        case 1: true
        case 0: false
        default: nil
        }
        if statusBarDarkIcons != next {
            statusBarDarkIcons = next
            setNeedsStatusBarAppearanceUpdate()
        }
        if let activeLandscapeVC = landscapeVC, activeLandscapeVC.statusBarDarkIcons != next {
            activeLandscapeVC.statusBarDarkIcons = next
            activeLandscapeVC.setNeedsStatusBarAppearanceUpdate()
        }
    }
}
