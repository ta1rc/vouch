import SwiftUI

/// The proof moment: live camera, one shot, review, seal.
struct CaptureView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss

    let goal: Goal
    let onSealed: (CheckIn) -> Void

    enum Stage: Equatable {
        case starting
        case live
        case review(UIImage, Data)
        case sealing
        case sealed
        case blocked(String)
    }

    @State private var camera = CameraController()
    @State private var stage: Stage = .starting
    @State private var errorMessage: String?
    @State private var flash = false
    @State private var sealScale: CGFloat = 0.4

    var body: some View {
        ZStack {
            Palette.ink.ignoresSafeArea()

            VStack(spacing: 16) {
                topBar
                viewfinder
                controls
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 12)

            if flash {
                Color.white.ignoresSafeArea().transition(.opacity)
            }
        }
        .foregroundStyle(Palette.paper)
        .task { await startCamera() }
        .onDisappear { camera.stop() }
        .animation(.spring(response: 0.4, dampingFraction: 0.85), value: stage)
    }

    // MARK: Parts

    private var topBar: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 4) {
                Text(goal.title).font(Typeface.display(24))
                TimelineView(.periodic(from: .now, by: 30)) { _ in
                    Text(windowLine)
                        .font(Typeface.caption)
                        .foregroundStyle(Palette.paper.opacity(0.7))
                }
            }
            Spacer()
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .semibold))
                    .frame(width: 44, height: 44)
                    .background(Palette.paper.opacity(0.12), in: .circle)
            }
            .accessibilityLabel("Close")
        }
        .padding(.top, 8)
    }

    @ViewBuilder
    private var viewfinder: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 32, style: .continuous)
                .fill(Palette.paper.opacity(0.06))

            switch stage {
            case .starting:
                ProgressView().tint(Palette.paper)
            case .live:
                CameraPreview(session: camera.session)
                    .clipShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
            case .review(let image, _):
                Image(uiImage: image).resizable().scaledToFill()
                    .clipShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
            case .sealing:
                ProgressView("Sealing…").tint(Palette.paper)
            case .sealed:
                VStack(spacing: 14) {
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 88))
                        .foregroundStyle(Palette.sun)
                        .scaleEffect(sealScale)
                    Text("Sealed.").font(Typeface.display(34))
                    Text("Your circle can see it now.")
                        .foregroundStyle(Palette.paper.opacity(0.75))
                }
            case .blocked(let message):
                VStack(spacing: 16) {
                    Image(systemName: "camera").font(.system(size: 40))
                    Text(message)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 24)
                    if message == AppError.cameraDenied.localizedDescription,
                       let url = URL(string: UIApplication.openSettingsURLString) {
                        Link("Open Settings", destination: url)
                            .font(.system(.body, weight: .semibold))
                            .foregroundStyle(Palette.sun)
                    }
                    #if DEBUG
                    if !CameraController.isAvailable {
                        Button("Use a test photo (simulator)") { useTestPhoto() }
                            .font(.system(.body, weight: .semibold))
                            .foregroundStyle(Palette.sun)
                    }
                    #endif
                }
            }
        }
        .aspectRatio(3 / 4, contentMode: .fit)
        .frame(maxHeight: .infinity)
    }

    @ViewBuilder
    private var controls: some View {
        VStack(spacing: 10) {
            if let errorMessage {
                Text(errorMessage)
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.sun)
                    .multilineTextAlignment(.center)
            }

            switch stage {
            case .live:
                HStack {
                    Color.clear.frame(width: 52, height: 52)
                    Spacer()
                    Button(action: shoot) {
                        ZStack {
                            SwiftUI.Circle().strokeBorder(Palette.paper, lineWidth: 4).frame(width: 82, height: 82)
                            SwiftUI.Circle().fill(Palette.paper).frame(width: 66, height: 66)
                        }
                    }
                    .accessibilityLabel("Take proof photo")
                    Spacer()
                    Button {
                        Haptics.tap()
                        Task { try? await camera.flip() }
                    } label: {
                        Image(systemName: "arrow.triangle.2.circlepath.camera")
                            .font(.system(size: 20))
                            .frame(width: 52, height: 52)
                            .background(Palette.paper.opacity(0.12), in: .circle)
                    }
                    .accessibilityLabel("Switch camera")
                }
                .padding(.horizontal, 12)
                Text("No filters. No gallery. Just now.")
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.paper.opacity(0.6))
            case .review(_, let jpeg):
                HStack(spacing: 12) {
                    Button("Retake") {
                        Haptics.tap()
                        stage = .live
                    }
                    .buttonStyle(QuietButtonStyle())
                    Button("Seal it") { Task { await seal(jpeg) } }
                        .buttonStyle(PrimaryButtonStyle(tint: Palette.moss))
                }
            default:
                Color.clear.frame(height: 82)
            }
        }
        .frame(minHeight: 120)
    }

    // MARK: Actions

    private var windowLine: String {
        switch GoalClock.status(for: goal, checkIns: []) {
        case .open(let minutes): "Window closes in \(minutes) min"
        case .anytime: "Any time today"
        default: "This window has closed"
        }
    }

    private func startCamera() async {
        guard CameraController.isAvailable else {
            stage = .blocked(AppError.cameraUnavailable.localizedDescription)
            return
        }
        guard await CameraController.requestAccess() else {
            stage = .blocked(AppError.cameraDenied.localizedDescription)
            return
        }
        do {
            try await camera.start()
            stage = .live
        } catch {
            stage = .blocked(AppError.from(error).localizedDescription)
        }
    }

    private func shoot() {
        Haptics.press()
        withAnimation(.easeOut(duration: 0.08)) { flash = true }
        Task {
            try? await Task.sleep(for: .milliseconds(90))
            withAnimation(.easeIn(duration: 0.25)) { flash = false }
        }
        Task {
            do {
                let raw = try await camera.capture()
                guard let processed = ProofImageProcessor.prepare(raw, mirrored: camera.position == .front) else {
                    throw AppError.cameraUnavailable
                }
                stage = .review(processed.preview, processed.jpeg)
            } catch {
                errorMessage = AppError.from(error).localizedDescription
            }
        }
    }

    private func seal(_ jpeg: Data) async {
        errorMessage = nil
        stage = .sealing
        do {
            let checkIn = try await model.backend.submitProof(for: goal, jpeg: jpeg)
            onSealed(checkIn)
            Haptics.seal()
            stage = .sealed
            withAnimation(.spring(response: 0.45, dampingFraction: 0.55)) { sealScale = 1 }
            try? await Task.sleep(for: .seconds(1.6))
            dismiss()
        } catch {
            Haptics.warn()
            let appError = AppError.from(error)
            errorMessage = appError.localizedDescription
            stage = appError == .outsideWindow ? .blocked(appError.localizedDescription) : .review(UIImage(data: jpeg) ?? UIImage(), jpeg)
        }
    }

    #if DEBUG
    private func useTestPhoto() {
        let data = DemoPhotoRenderer.render(category: goal.category, seed: Int.random(in: 0...3))
        if let image = UIImage(data: data) {
            errorMessage = nil
            stage = .review(image, data)
        }
    }
    #endif
}
