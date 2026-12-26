import SwiftUI
import Shared

struct ContentView: View {
    var deepLinkHost: String?
    var body: some View {
        ComposeView(deepLinkHost: deepLinkHost)
            .id(deepLinkHost ?? "home")
            .ignoresSafeArea(.keyboard)
    }
}

struct ComposeView: UIViewControllerRepresentable {
    var deepLinkHost: String?
    func makeUIViewController(context: Context) -> UIViewController {
        // Kotlin top-level functions are exposed to Swift on a <File>Kt class.
        MainViewControllerKt.MainViewController(deepLinkHost: deepLinkHost)
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
