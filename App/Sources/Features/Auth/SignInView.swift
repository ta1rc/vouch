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
                .presentationDetents([.medium])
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

private struct EmailSignInView: View {
    @Environment(AppModel.self) private var model
    @State private var email = ""
    @State private var code = ""
    @State private var codeSent = false
    @State private var errorMessage: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text(codeSent ? "Check your inbox" : "Your email")
                .font(Typeface.display(28))
            Text(codeSent ? "We sent a 6-digit code to \(email)." : "We'll send you a code. No password to remember.")
                .foregroundStyle(Palette.inkSoft)

            if codeSent {
                SoftField(placeholder: "123456", text: $code)
                    .keyboardType(.numberPad)
                    .textContentType(.oneTimeCode)
            } else {
                SoftField(placeholder: "you@example.com", text: $email)
                    .keyboardType(.emailAddress)
                    .textContentType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            }

            ErrorNote(message: errorMessage)
            Spacer()

            AsyncButton { await submit() } label: { Text(codeSent ? "Sign in" : "Send code") }
                .buttonStyle(PrimaryButtonStyle())
                .disabled(codeSent ? code.count < 6 : !email.contains("@"))
        }
        .foregroundStyle(Palette.ink)
        .padding(28)
        .paperBackground()
    }

    private func submit() async {
        errorMessage = nil
        do {
            if codeSent {
                try await model.backend.verifyEmailCode(email: email, code: code)
            } else {
                try await model.backend.sendEmailCode(to: email.trimmingCharacters(in: .whitespaces).lowercased())
                withAnimation { codeSent = true }
            }
        } catch {
            errorMessage = codeSent ? "That code didn't work. Check it and try again." : AppError.from(error).localizedDescription
        }
    }
}
