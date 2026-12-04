import FirebaseAnalytics
import FirebaseCore
import Foundation

/// Analytics do Firebase. Nunca envia conteúdo do currículo: só país/perfil, idioma, área e contagens.
@MainActor
protocol Metricas: AnyObject {
    func tela(_ nome: String)
    func evento(_ nome: String, _ dados: [String: Any])
    func consentimento(anunciosPermitidos: Bool)
}

extension Metricas {
    func evento(_ nome: String) { evento(nome, [:]) }
}

@MainActor
final class SemMetricas: Metricas {
    func tela(_ nome: String) {}
    func evento(_ nome: String, _ dados: [String: Any]) {}
    func consentimento(anunciosPermitidos: Bool) {}
}

@MainActor
final class MetricasFirebase: Metricas {
    /// Configura o Firebase (Analytics + Crashlytics) se o plist do build é deste bundle.
    /// O Debug usa o bundle `.debug`, que não está cadastrado: assim ele não suja os números reais.
    static func configurar() -> Metricas {
        guard let caminho = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
              let opcoes = FirebaseOptions(contentsOfFile: caminho),
              opcoes.bundleID == Bundle.main.bundleIdentifier else { return SemMetricas() }
        FirebaseApp.configure(options: opcoes)
        return MetricasFirebase()
    }

    func tela(_ nome: String) {
        Analytics.logEvent(AnalyticsEventScreenView, parameters: [AnalyticsParameterScreenName: nome, AnalyticsParameterScreenClass: nome])
    }

    func evento(_ nome: String, _ dados: [String: Any]) {
        Analytics.logEvent(nome, parameters: dados.mapValues { v -> Any in
            if let s = v as? String { return String(s.prefix(100)) }
            return v
        })
    }

    func consentimento(anunciosPermitidos: Bool) {
        let s: ConsentStatus = anunciosPermitidos ? .granted : .denied
        Analytics.setConsent([.analyticsStorage: .granted, .adStorage: s, .adUserData: s, .adPersonalization: s])
    }
}
