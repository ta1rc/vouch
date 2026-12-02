import SwiftUI

/// The circle's day: who showed up (as postcards), and who might need a nudge.
struct CircleView: View {
    @Environment(AppModel.self) private var model
    @Environment(CircleStore.self) private var store

    @State private var showingInvite = false
    @State private var nudged: Set<UUID> = []
    @State private var nudgeMessage: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    header
                    postcards
                    stillToCome
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 32)
            }
            .refreshable { await store.load(model.selectedCircle?.id) }
            .paperBackground()
            .toolbar(.hidden, for: .navigationBar)
        }
        .sheet(isPresented: $showingInvite) {
            if let circle = model.selectedCircle {
                InviteSheet(circle: circle)
                    .presentationDetents([.medium])
                    .presentationCornerRadius(32)
            }
        }
    }

    // MARK: Sections

    private var header: some View {
        HStack(alignment: .firstTextBaseline) {
            VStack(alignment: .leading, spacing: 4) {
                circlePicker
                Text("\(store.snapshot?.members.count ?? 0) people · today")
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
            }
            Spacer()
            Button {
                showingInvite = true
            } label: {
                Image(systemName: "person.badge.plus")
                    .font(.system(size: 18))
                    .frame(width: 44, height: 44)
                    .background(Palette.card, in: .circle)
                    .overlay(SwiftUI.Circle().strokeBorder(Palette.line))
            }
            .accessibilityLabel("Invite friends")
        }
        .foregroundStyle(Palette.ink)
        .padding(.top, 16)
    }

    @ViewBuilder
    private var circlePicker: some View {
        @Bindable var model = model
        if model.circles.count > 1 {
            Menu {
                Picker("Circle", selection: $model.selectedCircleID) {
                    ForEach(model.circles) { Text($0.name).tag(Optional($0.id)) }
                }
            } label: {
                HStack(spacing: 6) {
                    Text(model.selectedCircle?.name ?? "").font(Typeface.display(32))
                    Image(systemName: "chevron.down").font(.system(size: 14, weight: .semibold))
                }
                .foregroundStyle(Palette.ink)
            }
        } else {
            Text(model.selectedCircle?.name ?? "Your circle").font(Typeface.display(32))
        }
    }

    @ViewBuilder
    private var postcards: some View {
        let checkIns = store.todaysCheckIns
        if checkIns.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                Text("Quiet so far.")
                    .font(Typeface.display(22))
                Text("When someone shows up, their proof lands here.")
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
            }
            .foregroundStyle(Palette.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
            .background(Palette.card, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
        } else {
            LazyVStack(spacing: 22) {
                ForEach(Array(checkIns.enumerated()), id: \.element.id) { index, checkIn in
                    if let person = store.profile(for: checkIn.userID), let goal = store.goal(checkIn.goalID) {
                        Postcard(
                            checkIn: checkIn,
                            person: person,
                            goal: goal,
                            reactions: store.reactions(on: checkIn.id),
                            myUserID: model.userID,
                            tilt: index.isMultiple(of: 2) ? -0.8 : 0.8
                        ) { kind in
                            guard let me = model.userID else { return }
                            Task { await store.setReaction(kind, on: checkIn, by: me) }
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var stillToCome: some View {
        let waiting = store.friends(excluding: model.userID).filter { !store.showedUpToday($0.userID) }
        if !waiting.isEmpty {
            VStack(alignment: .leading, spacing: 14) {
                Text("Still to show up")
                    .font(Typeface.display(20))
                ForEach(waiting) { member in
                    HStack(spacing: 12) {
                        Avatar(profile: member.profile, size: 40, showedUp: false)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(member.profile.firstName).font(.system(.body, weight: .medium))
                            Text(nextWindowLine(for: member))
                                .font(Typeface.caption)
                                .foregroundStyle(Palette.inkSoft)
                        }
                        Spacer()
                        Button {
                            Task { await nudge(member) }
                        } label: {
                            Label(nudged.contains(member.userID) ? "Nudged" : "Nudge",
                                  systemImage: nudged.contains(member.userID) ? "checkmark" : "hand.wave")
                                .font(.system(.subheadline, weight: .semibold))
                                .padding(.horizontal, 14)
                                .frame(minHeight: 38)
                                .background(nudged.contains(member.userID) ? Palette.mossSoft : Palette.sun.opacity(0.18), in: Capsule())
                        }
                        .disabled(nudged.contains(member.userID))
                    }
                }
                ErrorNote(message: nudgeMessage)
            }
            .foregroundStyle(Palette.ink)
            .padding(20)
            .background(Palette.card, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Palette.line))
        }
    }

    private func nextWindowLine(for member: Member) -> String {
        let statuses = store.goals(of: member.userID).map(store.status(of:))
        for status in statuses {
            if case .open(let minutes) = status { return "Window open · \(minutes) min left" }
        }
        let opens = statuses.compactMap { status -> Int? in
            if case .upcoming(let start) = status { return start }
            return nil
        }.min()
        if let opens { return "Next window at \(DayWindow.format(opens))" }
        return statuses.isEmpty ? "No promises yet" : "Nothing open right now"
    }

    private func nudge(_ member: Member) async {
        Haptics.tap()
        nudgeMessage = await store.nudge(member)
        if nudgeMessage == nil {
            nudged.insert(member.userID)
        } else {
            Haptics.warn()
        }
    }
}

// MARK: - Postcard

struct Postcard: View {
    let checkIn: CheckIn
    let person: Profile
    let goal: Goal
    let reactions: [Reaction]
    let myUserID: UUID?
    let tilt: Double
    let onReact: (ReactionKind?) -> Void

    private var myReaction: ReactionKind? {
        reactions.first { $0.userID == myUserID }?.kind
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ProofImage(path: checkIn.photoPath)
                .frame(maxWidth: .infinity)
                .aspectRatio(4 / 5, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

            HStack(spacing: 10) {
                Avatar(profile: person, size: 34)
                VStack(alignment: .leading, spacing: 1) {
                    Text("\(person.firstName) · \(goal.title)")
                        .font(.system(.subheadline, weight: .semibold))
                        .lineLimit(1)
                    Text(checkIn.capturedAt.formatted(date: .omitted, time: .shortened))
                        .font(Typeface.caption)
                        .foregroundStyle(Palette.inkSoft)
                }
                Spacer()
            }

            if let note = checkIn.note, !note.isEmpty {
                Text("“\(note)”")
                    .font(Typeface.display(17))
                    .italic()
            }

            if checkIn.userID != myUserID {
                HStack(spacing: 8) {
                    ForEach(ReactionKind.allCases) { kind in
                        let selected = myReaction == kind
                        Button {
                            Haptics.tap()
                            onReact(selected ? nil : kind)
                        } label: {
                            Label(kind.label, systemImage: kind.symbol)
                                .font(.system(.footnote, weight: .medium))
                                .padding(.horizontal, 12)
                                .frame(minHeight: 36)
                                .foregroundStyle(selected ? Palette.paper : Palette.ink)
                                .background(selected ? Palette.moss : Palette.paperDeep, in: Capsule())
                        }
                        .accessibilityAddTraits(selected ? .isSelected : [])
                    }
                }
            }

            if !reactions.isEmpty {
                Text(reactionSummary)
                    .font(Typeface.caption)
                    .foregroundStyle(Palette.inkSoft)
            }
        }
        .foregroundStyle(Palette.ink)
        .padding(14)
        .background(Palette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .shadow(color: Palette.ink.opacity(0.08), radius: 14, y: 6)
        .rotationEffect(.degrees(tilt))
    }

    /// Private by design: no public counts, just a gentle sentence.
    private var reactionSummary: String {
        let count = reactions.count
        return count == 1 ? "1 friend saw this" : "\(count) friends saw this"
    }
}

// MARK: - Invite

struct InviteSheet: View {
    let circle: FriendCircle

    var body: some View {
        VStack(spacing: 20) {
            Text("Invite to \(circle.name)")
                .font(Typeface.display(26))
                .multilineTextAlignment(.center)
            Text(circle.inviteCode)
                .font(.system(size: 40, weight: .semibold, design: .monospaced))
                .tracking(6)
                .padding(.vertical, 18)
                .frame(maxWidth: .infinity)
                .background(Palette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                .textSelection(.enabled)
            Text("Friends enter this code when they join. Keep circles small: up to fifteen people.")
                .font(Typeface.caption)
                .foregroundStyle(Palette.inkSoft)
                .multilineTextAlignment(.center)
            Spacer()
            ShareLink(item: "Join my circle \"\(circle.name)\". Code: \(circle.inviteCode)") {
                Label("Share code", systemImage: "square.and.arrow.up")
            }
            .buttonStyle(PrimaryButtonStyle())
        }
        .foregroundStyle(Palette.ink)
        .padding(28)
        .paperBackground()
    }
}
