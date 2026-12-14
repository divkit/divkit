import DivKitComposeDemo
import SwiftUI

struct MainView: UIViewControllerRepresentable {
  /// The theme of the demo, `nil` for the theme of the system.
  @Binding var colorScheme: ColorScheme?

  func makeUIViewController(context _: Context) -> UIViewController {
    MainViewControllerKt.MainViewController { dark in
      colorScheme = dark.map { $0.boolValue ? .dark : .light }
    }
  }

  func updateUIViewController(_: UIViewController, context _: Context) {}
}
