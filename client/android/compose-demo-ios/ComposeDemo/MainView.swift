import DivKitComposeDemo
import SwiftUI

/// Hosts the Compose Multiplatform demo. Its UI is in the Kotlin `:compose-demo-common` module.
struct MainView: UIViewControllerRepresentable {
  func makeUIViewController(context _: Context) -> UIViewController {
    MainViewControllerKt.MainViewController()
  }

  func updateUIViewController(_: UIViewController, context _: Context) {}
}
