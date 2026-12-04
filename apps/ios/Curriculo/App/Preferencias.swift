import SwiftUI
import CurriculoKit

enum Aparencia: String, CaseIterable {
    case sistema, clara, escura
    var chave: String { switch self { case .sistema: "system"; case .clara: "light"; case .escura: "dark" } }
    var esquema: ColorScheme? { switch self { case .sistema: nil; case .clara: .light; case .escura: .dark } }
}

/// Aparência e idioma do app (UserDefaults). Idioma vazio = idioma do sistema.
@MainActor
final class Preferencias: ObservableObject {
    @Published var aparencia: Aparencia { didSet { UserDefaults.standard.set(aparencia.rawValue, forKey: "aparencia") } }
    @Published var idiomaApp: String { didSet { UserDefaults.standard.set(idiomaApp, forKey: "idiomaApp") } }

    init() {
        aparencia = Aparencia(rawValue: UserDefaults.standard.string(forKey: "aparencia") ?? "") ?? .sistema
        idiomaApp = UserDefaults.standard.string(forKey: "idiomaApp") ?? ""
    }

    var idiomaEfetivo: String { idiomaApp.isEmpty ? Idiomas.doSistema : idiomaApp }
}

// MARK: Textos do app no ambiente do SwiftUI (como o LocalTextos do Compose)

private struct ChaveTextos: EnvironmentKey {
    static let defaultValue = Textos.vazio
}

extension EnvironmentValues {
    var textos: Textos {
        get { self[ChaveTextos.self] }
        set { self[ChaveTextos.self] = newValue }
    }
}
