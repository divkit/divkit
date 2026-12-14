import SwiftUI

@main
struct ComposeDemoApp: App {
  @State private var colorScheme: ColorScheme?

  var body: some Scene {
    WindowGroup {
      // Compose applies the safe area insets itself.
      MainView(colorScheme: $colorScheme)
        .ignoresSafeArea()
        .preferredColorScheme(colorScheme)
    }
  }
}
