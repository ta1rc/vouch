import SwiftUI

/// Name → circle → first goal. Each step is one decision, so it's done in under a minute.
struct OnboardingView: View {
    @Environment(AppModel.self) private var model

    enum Step: Int, CaseIterable { case name, circle, goal }

    @State private var step: Step = .name
    @State private var name = ""
    @State private var circleMode: CircleMode = .join
    @State private var circleName = ""
    @State private var inviteCode = ""
    @State private var goal = GoalForm()
    @State private var errorMessage: String?

    enum CircleMode: String, CaseIterable, Identifiable {
        case join = "Join friends"
        case create = "Start a circle"
        var id: String { rawValue }
    }

    var body: some View {
        VStack(spacing: 0) {
            progress
                .padding(.horizontal, 28)
                .padding(.top, 12)

            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    switch step {
                    case .name: nameStep
                    case .circle: circleStep
                    case .goal: goalStep
                    }
                    ErrorNote(message: errorMessage)
                }
                .padding(28)
                .id(step)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
            }
            .scrollDismissesKeyboard(.interactively)

            footer
                .padding(.horizontal, 28)
                .padding(.bottom, 12)
        }
        .foregroundStyle(Palette.ink)
        .paperBackground()
        .animation(.spring(response: 0.45, dampingFraction: 0.85), value: step)
        .onAppear(perform: resumeFromSavedState)
    }

    // MARK: Steps

    private var nameStep: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text("What do your friends call you?")
                .font(Typeface.display(34))
            Text("This is how you'll appear in your circle.")
                .foregroundStyle(Palette.inkSoft)
            SoftField(placeholder: "Your name", text: $name)
                .textContentType(.givenName)
                .submitLabel(.next)
        }
    }

    private var circleStep: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text("Find your circle.")
                .font(Typeface.display(34))
            Text("Up to fifteen people who'll keep you honest, and who you'll keep honest back.")
                .foregroundStyle(Palette.inkSoft)

            Picker("Circle", selection: $circleMode) {
                ForEach(CircleMode.allCases) { Text($0.rawValue).tag($0) }
            }
            .pickerStyle(.segmented)

            switch circleMode {
            case .join:
                SoftField(placeholder: "Invite code", text: $inviteCode)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                if model.backend.isDemo {
                    Text("Demo: use code SUNRISE to join a circle of friends.")
                        .font(Typeface.caption)
                        .foregroundStyle(Palette.inkSoft)
                }
            case .create:
                SoftField(placeholder: "The 5am Club", text: $circleName)
                Text("You'll get a code to share with your friends.")
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
            }
        }
    }

    private var goalStep: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text("Your first promise.")
                .font(Typeface.display(34))
            Text("Start with one. You can add more any time.")
                .foregroundStyle(Palette.inkSoft)
            GoalEditor(form: $goal)
        }
    }

    // MARK: Chrome

    private var progress: some View {
        HStack(spacing: 6) {
            ForEach(Step.allCases, id: \.self) { item in
                Capsule()
                    .fill(item.rawValue <= step.rawValue ? Palette.moss : Palette.line)
                    .frame(height: 4)
            }
        }
        .accessibilityElement()
        .accessibilityLabel("Step \(step.rawValue + 1) of \(Step.allCases.count)")
    }

    private var footer: some View {
        VStack(spacing: 10) {
            AsyncButton { await advance() } label: { Text(primaryLabel) }
                .buttonStyle(PrimaryButtonStyle())
                .disabled(!canAdvance)
            if step == .goal {
                Button("I'll add one later") { model.finishOnboarding() }
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
                    .frame(minHeight: 44)
            }
        }
    }

    private var primaryLabel: String {
        switch step {
        case .name: "Continue"
        case .circle: circleMode == .join ? "Join circle" : "Create circle"
        case .goal: "Make the promise"
        }
    }

    private var canAdvance: Bool {
        switch step {
        case .name: !name.trimmingCharacters(in: .whitespaces).isEmpty
        case .circle: circleMode == .join ? inviteCode.count >= 4 : !circleName.trimmingCharacters(in: .whitespaces).isEmpty
        case .goal: goal.isValid
        }
    }

    // MARK: Actions

    private func resumeFromSavedState() {
        if let existing = model.profile?.displayName, !existing.isEmpty {
            name = existing
            step = model.circles.isEmpty ? .circle : .goal
        }
    }

    private func advance() async {
        errorMessage = nil
        do {
            switch step {
            case .name:
                try await model.updateName(name)
                step = model.circles.isEmpty ? .circle : .goal
            case .circle:
                if circleMode == .join {
                    try await model.joinCircle(code: inviteCode)
                } else {
                    try await model.createCircle(named: circleName)
                }
                Haptics.press()
                step = .goal
            case .goal:
                guard let userID = model.userID, let circle = model.selectedCircle else { return }
                _ = try await model.backend.createGoal(goal.draft(userID: userID, circleID: circle.id))
                Haptics.seal()
                model.finishOnboarding()
            }
        } catch {
            Haptics.warn()
            errorMessage = AppError.from(error).localizedDescription
        }
    }
}
