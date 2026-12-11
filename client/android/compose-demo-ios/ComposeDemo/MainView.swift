import DivKitComposeDemo
import SwiftUI

struct MainView: UIViewControllerRepresentable {
  func makeUIViewController(context _: Context) -> UIViewController {
    MainViewControllerKt.MainViewController()
  }

  func updateUIViewController(_: UIViewController, context _: Context) {}
}
