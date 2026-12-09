import SwiftUI

@main
struct ComposeDemoApp: App {
  var body: some Scene {
    WindowGroup {
      // Compose applies the safe area insets itself.
      MainView().ignoresSafeArea()
    }
  }
}
