import AuthenticationServices
import CryptoKit
import SwiftUI

struct SignInView: View {
    @Environment(AppModel.self) private var model
    @State private var nonce = ""
    @State private var errorMessage: String?
    @State private var showEmail = false

    var body: some View {
        VStack(spacing: 0) {
            SceneBackdrop(category: .run)
                .frame(maxWidth: .infinity)
                .frame(height: 360)
                .clipped()
                .ignoresSafeArea(edges: .top)

            VStack(alignment: .leading, spacing: 14) {
                Text("Seen, not shown.")
                    .font(Typeface.display(40))
                Text("A small circle of friends, keeping each other honest about the things that matter.")
                    .font(Typeface.body)
                    .foregroundStyle(Palette.inkSoft)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .foregroundStyle(Palette.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 28)
            .padding(.top, 8)

            Spacer(minLength: 24)

            VStack(spacing: 12) {
                ErrorNote(message: errorMessage)

                if model.backend.isDemo {
                    DemoBadge()
                    AsyncButton {
                        await signInWithApple(idToken: "demo", nonce: "demo")
                    } label: { Text("Explore the demo") }
                    .buttonStyle(PrimaryButtonStyle())
                } else {
                    SignInWithAppleButton(.continue) { request in
                        nonce = Self.randomNonce()
                        request.requestedScopes = [.fullName]
                        request.nonce = Self.sha256(nonce)
                    } onCompletion: { result in
                        handleApple(result)
                    }
                    .signInWithAppleButtonStyle(.black)
                    .frame(height: 54)
                    .clipShape(Capsule())

                    Button("Continue with email") { showEmail = true }
                        .buttonStyle(QuietButtonStyle())
                }
            }
            .padding(.horizontal, 28)
            .padding(.bottom, 20)
        }
        .paperBackground()
        .sheet(isPresented: $showEmail) {
            EmailSignInView()
                .presentationDetents([.large])
                .presentationCornerRadius(32)
        }
    }

    private func handleApple(_ result: Result<ASAuthorization, Error>) {
        switch result {
        case .success(let authorization):
            guard
                let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
                let tokenData = credential.identityToken,
                let token = String(data: tokenData, encoding: .utf8)
            else {
                errorMessage = "Apple didn't return a sign-in token. Please try again."
                return
            }
            let givenName = credential.fullName?.givenName
            Task {
                await signInWithApple(idToken: token, nonce: nonce)
                // Apple only shares the name on first sign-in; keep it if we got it.
                if let givenName, !givenName.isEmpty, model.profile?.displayName.isEmpty ?? true {
                    try? await model.updateName(givenName)
                }
            }
        case .failure(let error):
            if (error as? ASAuthorizationError)?.code == .canceled { return }
            errorMessage = AppError.from(error).localizedDescription
        }
    }

    private func signInWithApple(idToken: String, nonce: String) async {
        do {
            errorMessage = nil
            try await model.backend.signInWithApple(idToken: idToken, nonce: nonce)
        } catch {
            errorMessage = AppError.from(error).localizedDescription
        }
    }

    static func randomNonce(length: Int = 32) -> String {
        let charset = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        var generator = SystemRandomNumberGenerator()
        return String((0..<length).map { _ in charset.randomElement(using: &generator)! })
    }

    static func sha256(_ input: String) -> String {
        SHA256.hash(data: Data(input.utf8)).map { String(format: "%02x", $0) }.joined()
    }
}

/// Email + password while email codes need a custom mail sender.
/// The one-time-code methods stay on Backend for when that's set up.
private struct EmailSignInView: View {
    @Environment(AppModel.self) private var model

    enum Mode: String, CaseIterable, Identifiable {
        case signIn = "Sign in"
        case signUp = "Create account"
        var id: String { rawValue }
    }

    @State private var mode: Mode = .signIn
    @State private var email = ""
    @State private var password = ""
    @State private var errorMessage: String?

    private var trimmedEmail: String { email.trimmingCharacters(in: .whitespaces).lowercased() }
    private var canSubmit: Bool { trimmedEmail.contains("@") && password.count >= (mode == .signUp ? 8 : 1) }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Picker("Mode", selection: $mode) {
                ForEach(Mode.allCases) { Text($0.rawValue).tag($0) }
            }
            .pickerStyle(.segmented)

            SoftField(placeholder: "you@example.com", text: $email)
                .keyboardType(.emailAddress)
                .textContentType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()

            SecureField(mode == .signUp ? "Password (8+ characters)" : "Password", text: $password)
                .textContentType(mode == .signUp ? .newPassword : .password)
                .font(Typeface.display(22))
                .padding(.horizontal, 20)
                .frame(minHeight: 62)
                .background(Palette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Palette.line))
                .submitLabel(.go)
                .onSubmit { if canSubmit { Task { await submit() } } }

            ErrorNote(message: errorMessage)
            Spacer()

            AsyncButton { await submit() } label: { Text(mode.rawValue) }
                .buttonStyle(PrimaryButtonStyle())
                .disabled(!canSubmit)
        }
        .foregroundStyle(Palette.ink)
        .padding(28)
        .paperBackground()
        .onChange(of: mode) { errorMessage = nil }
    }

    private func submit() async {
        errorMessage = nil
        do {
            switch mode {
            case .signIn: try await model.backend.signIn(email: trimmedEmail, password: password)
            case .signUp: try await model.backend.signUp(email: trimmedEmail, password: password)
            }
        } catch {
            Haptics.warn()
            errorMessage = AppError.from(error).localizedDescription
        }
    }
}
