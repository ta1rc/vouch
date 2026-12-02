import SwiftUI

struct YouView: View {
    @Environment(AppModel.self) private var model

    @State private var name = ""
    @State private var joiningCode = ""
    @State private var newCircleName = ""
    @State private var circleToLeave: FriendCircle?
    @State private var confirmDelete = false
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            Form {
                Section("Your name") {
                    TextField("Name", text: $name)
                        .textContentType(.givenName)
                        .onSubmit { Task { await saveName() } }
                }

                Section {
                    ForEach(model.circles) { circle in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(circle.name)
                                Text("Code \(circle.inviteCode)")
                                    .font(Typeface.caption)
                                    .foregroundStyle(Palette.inkSoft)
                            }
                            Spacer()
                            if circle.id == model.selectedCircle?.id {
                                Image(systemName: "checkmark").foregroundStyle(Palette.moss)
                            }
                        }
                        .contentShape(Rectangle())
                        .onTapGesture { model.selectedCircleID = circle.id }
                        .swipeActions {
                            Button("Leave", role: .destructive) { circleToLeave = circle }
                        }
                    }
                    HStack {
                        TextField("Invite code", text: $joiningCode)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                        AsyncButton { await join() } label: { Text("Join") }
                            .disabled(joiningCode.count < 4)
                    }
                    HStack {
                        TextField("New circle name", text: $newCircleName)
                        AsyncButton { await create() } label: { Text("Create") }
                            .disabled(newCircleName.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                } header: {
                    Text("Circles")
                } footer: {
                    ErrorNote(message: errorMessage)
                }

                Section {
                    Button("Sign out") { Task { await model.signOut() } }
                    Button("Delete account", role: .destructive) { confirmDelete = true }
                } footer: {
                    Text("Version \(AppConfig.appVersion)")
                }
            }
            .scrollContentBackground(.hidden)
            .paperBackground()
            .navigationTitle(model.profile?.firstName ?? "You")
        }
        .onAppear { name = model.profile?.displayName ?? "" }
        .confirmationDialog(
            "Leave \(circleToLeave?.name ?? "this circle")?",
            isPresented: Binding(get: { circleToLeave != nil }, set: { if !$0 { circleToLeave = nil } }),
            titleVisibility: .visible
        ) {
            Button("Leave circle", role: .destructive) {
                guard let circle = circleToLeave else { return }
                Task { await leave(circle) }
            }
        } message: {
            Text("Your goals in this circle will be removed.")
        }
        .confirmationDialog("Delete your account?", isPresented: $confirmDelete, titleVisibility: .visible) {
            Button("Delete everything", role: .destructive) { Task { await deleteAccount() } }
        } message: {
            Text("Your profile, goals and proof are permanently deleted. This can't be undone.")
        }
    }

    private func saveName() async {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty, trimmed != model.profile?.displayName else { return }
        await run { try await model.updateName(trimmed) }
    }

    private func join() async {
        await run { try await model.joinCircle(code: joiningCode) }
        if errorMessage == nil { joiningCode = "" }
    }

    private func create() async {
        await run { try await model.createCircle(named: newCircleName) }
        if errorMessage == nil { newCircleName = "" }
    }

    private func leave(_ circle: FriendCircle) async {
        await run { try await model.leaveCircle(circle) }
    }

    private func deleteAccount() async {
        await run { try await model.deleteAccount() }
    }

    private func run(_ work: () async throws -> Void) async {
        errorMessage = nil
        do {
            try await work()
        } catch {
            errorMessage = AppError.from(error).localizedDescription
        }
    }
}
