import Foundation

/**
 Textos de um idioma, já com a cadeia de reserva aplicada (idioma → pt-PT→pt-BR → en).
 `t` procura em "ui" e depois em "resume": o editor usa os títulos de seção do currículo como rótulo.
 */
public struct Textos: Sendable {
    public let idioma: String
    public let ui: [String: JSON]
    public let resume: [String: JSON]

    public init(idioma: String, ui: [String: JSON], resume: [String: JSON]) {
        self.idioma = idioma
        self.ui = ui
        self.resume = resume
    }

    public var rtl: Bool { ["ar", "fa", "he", "ur"].contains(Idiomas.base(idioma)) }
    public var locale: Locale { Locale(identifier: idioma) }

    public func t(_ chave: String, _ params: [String: Any] = [:]) -> String {
        var s = (ui[chave] ?? resume[chave])?.texto ?? chave
        for (k, v) in params { s = s.replacingOccurrences(of: "{\(k)}", with: "\(v)") }
        return s
    }

    public func lista(_ chave: String) -> [String] { (resume[chave] ?? ui[chave]).textos }

    public static let vazio = Textos(idioma: "en", ui: [:], resume: [:])
}

public enum Idiomas {
    /// Os 21 arquivos de shared/i18n (mesma lista de config/app.json).
    public static let suportados = ["en", "pt-BR", "pt-PT", "es", "fr", "de", "it", "nl", "pl", "ro", "ru", "uk", "tr", "ar", "hi", "id", "vi", "th", "ja", "ko", "zh-Hans"]

    public static func base(_ tag: String) -> String { String(tag.split(separator: "-").first ?? "").lowercased() }

    public static func cadeia(_ tag: String) -> [String] {
        var c = [tag]
        if tag == "pt-PT" { c.append("pt-BR") }
        if tag != "en" { c.append("en") }
        return c
    }

    /// Idioma suportado mais próximo do sistema: pt-PT só para Portugal (e países africanos de língua portuguesa).
    public static func resolver(linguagem: String, regiao: String) -> String {
        let l = linguagem.lowercased()
        switch l {
        case "pt": return ["PT", "AO", "MZ", "CV", "GW", "ST", "TL"].contains(regiao.uppercased()) ? "pt-PT" : "pt-BR"
        case "zh": return "zh-Hans"
        case "in": return "id"
        default: return suportados.first { $0 == l } ?? "en"
        }
    }

    /// Idioma do aparelho (ou do app, em Ajustes > Currículo ATS > Idioma).
    public static var doSistema: String {
        let l = Locale(identifier: Locale.preferredLanguages.first ?? "en")
        return resolver(linguagem: l.language.languageCode?.identifier ?? "en", regiao: l.region?.identifier ?? "")
    }
}
