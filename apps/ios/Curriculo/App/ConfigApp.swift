import Foundation

/// Valores do build (Info.plist ← Config/*.xcconfig ← config/app.json).
struct ConfigApp: Sendable {
    let banner: String
    let intersticial: String
    /// Unidade nativa; vazia = banner na lista.
    let nativo: String
    /// Volta ao app depois de 1 min fora; vazia = desligado.
    let appOpen: String
    /// Intersticial premiado da oferta "24 h sem anúncios"; vazia = sem a oferta.
    let premiado: String
    /// "2.0.0 (200)"
    let versao: String

    static let atual = ConfigApp(Bundle.main)

    init(_ b: Bundle) {
        func texto(_ k: String) -> String { (b.object(forInfoDictionaryKey: k) as? String) ?? "" }
        banner = texto("CurriculoAdBanner")
        intersticial = texto("CurriculoAdInterstitial")
        nativo = texto("CurriculoAdNative")
        appOpen = texto("CurriculoAdAppOpen")
        premiado = texto("CurriculoAdRewardedInterstitial")
        versao = "\(texto("CFBundleShortVersionString")) (\(texto("CFBundleVersion")))"
    }
}
