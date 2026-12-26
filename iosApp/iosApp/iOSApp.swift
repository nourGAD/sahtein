import SwiftUI

@main
struct iOSApp: App {
    @State private var deepLinkHost: String? = nil
    var body: some Scene {
        WindowGroup {
            ContentView(deepLinkHost: deepLinkHost)
                .onOpenURL { url in
                    // sahtein://calories | sahtein://workout | sahtein://plan
                    deepLinkHost = url.host
                }
        }
    }
}
