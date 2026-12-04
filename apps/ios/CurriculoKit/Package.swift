// swift-tools-version:6.0
// Núcleo do app iOS: modelo do currículo, perfis, textos e repositório, sem UI.
// Mesmas regras do Android (apps/android/core/model e core/data). Teste com `swift test` nesta pasta (macOS):
// os testes leem a base única direto de ../../shared.
import PackageDescription

let package = Package(
    name: "CurriculoKit",
    platforms: [.iOS(.v16), .macOS(.v13)],
    products: [.library(name: "CurriculoKit", targets: ["CurriculoKit"])],
    targets: [
        .target(name: "CurriculoKit"),
        .testTarget(name: "CurriculoKitTests", dependencies: ["CurriculoKit"]),
    ],
    // Modo Swift 5 (como o target do app): o projeto é escrito no Linux e compilado só no Xcode Cloud.
    swiftLanguageModes: [.v5]
)
