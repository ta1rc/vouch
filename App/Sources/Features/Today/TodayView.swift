import SwiftUI

struct TodayView: View {
    @Environment(AppModel.self) private var model
    @Environment(CircleStore.self) private var store

    @State private var capturing: Goal?
    @State private var addingGoal = false
    @State private var goalToRelease: Goal?

    private var myGoals: [Goal] {
        guard let userID = model.userID else { return [] }
        return store.goals(of: userID).sorted { rank(store.status(of: $0)) < rank(store.status(of: $1)) }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    header
                    if let nudge = store.snapshot?.nudgesReceived.first, let from = store.profile(for: nudge.fromUser) {
                        NudgeBanner(from: from, at: nudge.createdAt)
                    }
                    circleRow
                    goalsSection
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 32)
            }
            .refreshable { await store.load(model.selectedCircle?.id) }
            .paperBackground()
            .toolbar(.hidden, for: .navigationBar)
        }
        .fullScreenCover(item: $capturing) { goal in
            CaptureView(goal: goal) { checkIn in store.didSeal(checkIn) }
        }
        .sheet(isPresented: $addingGoal) {
            if let circle = model.selectedCircle {
                NewGoalSheet(circle: circle) { store.didCreate($0) }
            }
        }
        .confirmationDialog(
            "Let go of this goal?",
            isPresented: Binding(get: { goalToRelease != nil }, set: { if !$0 { goalToRelease = nil } }),
            titleVisibility: .visible,
            presenting: goalToRelease
        ) { goal in
            Button("Let it go", role: .destructive) { Task { await store.archive(goal) } }
        } message: { _ in
            Text("Your past proof stays in your archive.")
        }
    }

    // MARK: Sections

    private var header: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(Date.now.formatted(.dateTime.weekday(.wide).day().month(.wide)).uppercased())
                .font(Typeface.micro)
                .tracking(1.4)
                .foregroundStyle(Palette.inkSoft)
            Text("\(greeting), \(model.profile?.firstName ?? "friend").")
                .font(Typeface.display(34))
                .foregroundStyle(Palette.ink)
            Text(coachLine)
                .font(Typeface.body)
                .foregroundStyle(Palette.inkSoft)
            if model.backend.isDemo { DemoBadge().padding(.top, 6) }
        }
        .padding(.top, 16)
    }

    private var circleRow: some View {
        let friends = store.friends(excluding: model.userID)
        let showedUp = friends.filter { store.showedUpToday($0.userID) }.count
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(model.selectedCircle?.name ?? "Your circle")
                    .font(Typeface.display(20))
                Spacer()
                if !friends.isEmpty {
                    Text("\(showedUp) of \(friends.count) showed up")
                        .font(Typeface.caption)
                        .foregroundStyle(Palette.inkSoft)
                }
            }
            if friends.isEmpty {
                Text("It's just you so far. Share your circle's code from the Circle tab.")
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 14) {
                        ForEach(friends) { member in
                            VStack(spacing: 6) {
                                Avatar(profile: member.profile, size: 48, showedUp: store.showedUpToday(member.userID))
                                Text(member.profile.firstName)
                                    .font(Typeface.micro)
                                    .foregroundStyle(Palette.inkSoft)
                                    .lineLimit(1)
                            }
                            .frame(width: 56)
                        }
                    }
                }
            }
        }
        .padding(18)
        .background(Palette.card, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Palette.line))
    }

    @ViewBuilder
    private var goalsSection: some View {
        if store.snapshot == nil, store.isLoading {
            ProgressView().frame(maxWidth: .infinity, minHeight: 200)
        } else if myGoals.isEmpty {
            EmptyGoalCard { addingGoal = true }
        } else {
            VStack(spacing: 16) {
                ForEach(myGoals) { goal in
                    GoalCard(
                        goal: goal,
                        status: store.status(of: goal),
                        companions: store.companions(for: goal),
                        weekCount: GoalClock.countThisWeek(for: goal, checkIns: store.snapshot?.checkIns ?? []),
                        onCapture: { capturing = goal }
                    )
                    .contextMenu {
                        Button("Let go of this goal", systemImage: "leaf.arrow.triangle.circlepath") { goalToRelease = goal }
                    }
                }
                Button { addingGoal = true } label: {
                    Label("Add a promise", systemImage: "plus")
                }
                .buttonStyle(QuietButtonStyle())
            }
        }
        ErrorNote(message: store.errorMessage)
    }

    // MARK: Copy

    private var greeting: String {
        switch Calendar.current.component(.hour, from: .now) {
        case 4..<12: "Good morning"
        case 12..<17: "Good afternoon"
        default: "Good evening"
        }
    }

    private var coachLine: String {
        let statuses = myGoals.map(store.status(of:))
        let sealed = statuses.filter { if case .sealed = $0 { true } else { false } }.count
        let open = statuses.filter(\.canCapture).count
        if statuses.isEmpty { return "One promise is enough to start." }
        if sealed == statuses.count { return "Everything's sealed. Rest is part of it." }
        if open > 0 { return open == 1 ? "One window is open. Still time." : "\(open) windows are open. Still time." }
        return "\(sealed) of \(statuses.count) sealed. The rest are coming."
    }

    private func rank(_ status: GoalStatus) -> Int {
        switch status {
        case .open: 0
        case .anytime: 1
        case .upcoming: 2
        case .sealed: 3
        case .missed: 4
        }
    }
}

// MARK: - Goal card

struct GoalCard: View {
    let goal: Goal
    let status: GoalStatus
    let companions: [Profile]
    let weekCount: Int
    let onCapture: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ZStack(alignment: .topLeading) {
                SceneBackdrop(category: goal.category)
                    .frame(height: 150)
                    .clipped()
                StatusPill(status: status)
                    .padding(14)
            }
            .frame(height: 150)
            .saturation(isMissed ? 0.3 : 1)

            VStack(alignment: .leading, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(goal.title)
                        .font(Typeface.display(24))
                        .foregroundStyle(Palette.ink)
                    Text(detailLine)
                        .font(Typeface.caption)
                        .foregroundStyle(Palette.inkSoft)
                }

                if !companions.isEmpty {
                    HStack(spacing: 8) {
                        FacePile(profiles: companions, size: 24)
                        Text(companionLine)
                            .font(Typeface.caption)
                            .foregroundStyle(Palette.inkSoft)
                            .lineLimit(1)
                    }
                }

                if case .sealed(let checkIn) = status {
                    HStack(spacing: 12) {
                        ProofImage(path: checkIn.photoPath)
                            .frame(width: 52, height: 52)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        Text("Sealed at \(checkIn.capturedAt.formatted(date: .omitted, time: .shortened))")
                            .font(.system(.subheadline, weight: .medium))
                            .foregroundStyle(Palette.moss)
                        Spacer()
                        Image(systemName: "checkmark.seal.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(Palette.moss)
                    }
                } else if status.canCapture {
                    Button {
                        Haptics.press()
                        onCapture()
                    } label: {
                        Label("Show proof", systemImage: "camera")
                    }
                    .buttonStyle(PrimaryButtonStyle(tint: Palette.moss))
                }
            }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.card)
        }
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).strokeBorder(Palette.line))
    }

    private var isMissed: Bool {
        if case .missed = status { return true }
        return false
    }

    private var detailLine: String {
        var parts: [String] = []
        switch goal.cadence {
        case .daily: parts.append("Every day")
        case .weekly: parts.append("\(weekCount) of \(goal.timesPerWeek ?? 1) this week")
        case .overall:
            if let target = goal.targetDate { parts.append("By \(target)") }
        }
        if let window = goal.window { parts.append(window.label) }
        return parts.joined(separator: " · ")
    }

    private var companionLine: String {
        let names = companions.map(\.firstName)
        let joined = names.count <= 2 ? names.joined(separator: " and ") : "\(names[0]) and \(names.count - 1) others"
        return "\(joined) \(goal.category.doneVerb) today"
    }
}

struct StatusPill: View {
    let status: GoalStatus

    var body: some View {
        Text(text)
            .font(Typeface.micro)
            .foregroundStyle(foreground)
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(background, in: Capsule())
    }

    private var text: String {
        switch status {
        case .sealed: "Sealed"
        case .open(let minutes): minutes < 60 ? "Open · \(minutes) min left" : "Open · closes in \(minutes / 60)h \(minutes % 60)m"
        case .upcoming(let opensAt): "Opens \(DayWindow.format(opensAt))"
        case .missed: "Window closed"
        case .anytime: "Any time today"
        }
    }

    private var foreground: Color {
        switch status {
        case .open: Palette.paper
        default: Palette.ink
        }
    }

    private var background: Color {
        switch status {
        case .open: Palette.moss
        case .sealed: Palette.mossSoft
        default: Palette.card.opacity(0.92)
        }
    }
}

private struct EmptyGoalCard: View {
    let action: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            SceneBackdrop(category: .other).frame(height: 160).clipped()
            VStack(alignment: .leading, spacing: 12) {
                Text("No promises yet.")
                    .font(Typeface.display(24))
                Text("Pick one thing you'll show up for. Your circle will see it.")
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
                Button("Make your first promise", action: action)
                    .buttonStyle(PrimaryButtonStyle(tint: Palette.moss))
            }
            .foregroundStyle(Palette.ink)
            .padding(18)
            .background(Palette.card)
        }
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).strokeBorder(Palette.line))
    }
}

private struct NudgeBanner: View {
    let from: Profile
    let at: Date

    var body: some View {
        HStack(spacing: 12) {
            Avatar(profile: from, size: 36)
            VStack(alignment: .leading, spacing: 2) {
                Text("\(from.firstName) nudged you")
                    .font(.system(.subheadline, weight: .semibold))
                Text(at.formatted(.relative(presentation: .named)))
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
            }
            Spacer()
            Image(systemName: "hand.wave")
                .foregroundStyle(Palette.sun)
        }
        .foregroundStyle(Palette.ink)
        .padding(14)
        .background(Palette.sun.opacity(0.14), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

/// Loads a proof photo through the backend (signed URL), with a soft placeholder.
struct ProofImage: View {
    @Environment(AppModel.self) private var model
    let path: String
    @State private var url: URL?

    var body: some View {
        AsyncImage(url: url, transaction: Transaction(animation: .easeOut(duration: 0.25))) { phase in
            switch phase {
            case .success(let image): image.resizable().scaledToFill()
            default: Palette.paperDeep
            }
        }
        .task(id: path) { url = try? await model.backend.photoURL(for: path) }
    }
}
