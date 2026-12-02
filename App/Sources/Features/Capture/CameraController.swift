import AVFoundation
import SwiftUI
import UIKit

/// Live camera for proof. There is deliberately no photo-library path anywhere in the app:
/// proof is always captured in the moment.
final class CameraController: NSObject, @unchecked Sendable {
    let session = AVCaptureSession()

    private let queue = DispatchQueue(label: "camera.session")
    private let output = AVCapturePhotoOutput()
    private let lock = NSLock()
    private var input: AVCaptureDeviceInput?
    private var pending: CheckedContinuation<Data, Error>?
    private(set) var position: AVCaptureDevice.Position = .back

    static var isAvailable: Bool {
        AVCaptureDevice.default(for: .video) != nil
    }

    static func requestAccess() async -> Bool {
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: true
        case .notDetermined: await AVCaptureDevice.requestAccess(for: .video)
        default: false
        }
    }

    func start() async throws {
        try await perform { [self] in
            if input == nil {
                session.beginConfiguration()
                session.sessionPreset = .photo
                try attachCamera(at: position)
                guard session.canAddOutput(output) else { throw AppError.cameraUnavailable }
                session.addOutput(output)
                output.maxPhotoQualityPrioritization = .balanced
                session.commitConfiguration()
            }
            if !session.isRunning { session.startRunning() }
        }
    }

    func stop() {
        queue.async { [self] in
            if session.isRunning { session.stopRunning() }
        }
    }

    func flip() async throws {
        try await perform { [self] in
            let next: AVCaptureDevice.Position = position == .back ? .front : .back
            session.beginConfiguration()
            defer { session.commitConfiguration() }
            try attachCamera(at: next)
            position = next
        }
    }

    func capture() async throws -> Data {
        try await withCheckedThrowingContinuation { continuation in
            lock.withLock { pending = continuation }
            queue.async { [self] in
                let settings = AVCapturePhotoSettings(format: [AVVideoCodecKey: AVVideoCodecType.jpeg])
                settings.flashMode = .off
                output.capturePhoto(with: settings, delegate: self)
            }
        }
    }

    // MARK: Private

    private func attachCamera(at position: AVCaptureDevice.Position) throws {
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position) else {
            throw AppError.cameraUnavailable
        }
        let newInput = try AVCaptureDeviceInput(device: device)
        if let input { session.removeInput(input) }
        guard session.canAddInput(newInput) else {
            if let input { session.addInput(input) }
            throw AppError.cameraUnavailable
        }
        session.addInput(newInput)
        input = newInput
    }

    private func perform(_ work: @escaping @Sendable () throws -> Void) async throws {
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
            queue.async {
                do {
                    try work()
                    continuation.resume()
                } catch {
                    continuation.resume(throwing: error)
                }
            }
        }
    }

    private func finish(_ result: Result<Data, Error>) {
        let continuation = lock.withLock {
            defer { pending = nil }
            return pending
        }
        continuation?.resume(with: result)
    }
}

extension CameraController: AVCapturePhotoCaptureDelegate {
    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        if let error {
            finish(.failure(error))
        } else if let data = photo.fileDataRepresentation() {
            finish(.success(data))
        } else {
            finish(.failure(AppError.cameraUnavailable))
        }
    }
}

/// Shows the live camera feed.
struct CameraPreview: UIViewRepresentable {
    let session: AVCaptureSession

    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }

    func makeUIView(context: Context) -> PreviewView {
        let view = PreviewView()
        view.previewLayer.session = session
        view.previewLayer.videoGravity = .resizeAspectFill
        return view
    }

    func updateUIView(_ uiView: PreviewView, context: Context) {}
}

enum ProofImageProcessor {
    static let maxDimension: CGFloat = 1600

    /// Downscales and re-encodes the photo. Re-encoding drops EXIF metadata,
    /// including any GPS location, so nothing private leaks with the proof.
    static func prepare(_ data: Data, mirrored: Bool) -> (jpeg: Data, preview: UIImage)? {
        guard let source = UIImage(data: data) else { return nil }
        let scale = min(1, maxDimension / max(source.size.width, source.size.height))
        let size = CGSize(width: (source.size.width * scale).rounded(), height: (source.size.height * scale).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: size, format: format).image { context in
            if mirrored {
                context.cgContext.translateBy(x: size.width, y: 0)
                context.cgContext.scaleBy(x: -1, y: 1)
            }
            source.draw(in: CGRect(origin: .zero, size: size))
        }
        guard let jpeg = image.jpegData(compressionQuality: 0.8) else { return nil }
        return (jpeg, image)
    }
}
