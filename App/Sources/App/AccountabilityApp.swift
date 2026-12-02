import SwiftUI

@main
struct AccountabilityApp: App {
    @State private var model = AppModel(backend: BackendFactory.make())

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .tint(Palette.moss)
                .preferredColorScheme(.light)
                .task { model.start() }
        }
    }
}

struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        ZStack {
            switch model.phase {
            case .launching:
                Palette.paper.ignoresSafeArea()
            case .signedOut:
                SignInView().transition(.opacity)
            case .onboarding:
                OnboardingView().transition(.opacity)
            case .ready:
                MainTabView().transition(.opacity)
            case .failed(let message):
                FailureView(message: message)
            }
        }
        .animation(.easeInOut(duration: 0.35), value: model.phase)
    }
}

struct MainTabView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.scenePhase) private var scenePhase
    var body: some View {
        TabView {
            TodayView().tabItem { Label("Today", systemImage: "sun.horizon") }
            CircleView().tabItem { Label("Circle", systemImage: "person.2") }
            YouView().tabItem { Label("You", systemImage: "person.crop.circle") }
        }
        .environment(model.circleStore)
        .task(id: model.selectedCircle?.id) { await model.circleStore.load(model.selectedCircle?.id) }
        .onChange(of: scenePhase) { _, phase in
            // Windows open and close while the app is in the background.
            if phase == .active { Task { await model.circleStore.load(model.selectedCircle?.id) } }
        }
    }
}

private struct FailureView: View {
    @Environment(AppModel.self) private var model
    let message: String

    var body: some View {
        VStack(spacing: 20) {
            Spacer()
            Text("We couldn't load your circle.")
                .font(Typeface.display(26))
                .multilineTextAlignment(.center)
            Text(message)
                .font(Typeface.body)
                .foregroundStyle(Palette.inkSoft)
                .multilineTextAlignment(.center)
            Spacer()
            AsyncButton { await model.loadAccount() } label: { Text("Try again") }
                .buttonStyle(PrimaryButtonStyle())
            Button("Sign out") { Task { await model.signOut() } }
                .foregroundStyle(Palette.inkSoft)
        }
        .padding(28)
        .foregroundStyle(Palette.ink)
        .paperBackground()
    }
}
