import CurriculoKit
import SwiftUI
import UIKit
import WebKit

/**
 Ponte com o motor comum (shared/render/curriculo.js), o mesmo do Android e do gate de ATS.
 A página vem do bundle (pasta "shared"), sem rede: links do currículo não navegam.
 Uma instância por tela de prévia.
 */
@MainActor
final class MotorCurriculo: NSObject, ObservableObject, WKNavigationDelegate {
    let webView: WKWebView
    private let base: BaseCompartilhada
    private var pronto = false
    private var esperando: [CheckedContinuation<Void, Never>] = []

    init(base: BaseCompartilhada) {
        self.base = base
        let config = WKWebViewConfiguration()
        config.websiteDataStore = .nonPersistent()
        webView = WKWebView(frame: .zero, configuration: config)
        super.init()
        webView.navigationDelegate = self
        webView.isOpaque = false
        webView.backgroundColor = .clear
        #if DEBUG
        if #available(iOS 16.4, *) { webView.isInspectable = true }
        #endif
        let render = base.pasta.appendingPathComponent("render")
        webView.loadFileURL(render.appendingPathComponent("index.html"), allowingReadAccessTo: render)
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        pronto = true
        esperando.forEach { $0.resume() }
        esperando = []
    }

    func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping @MainActor (WKNavigationActionPolicy) -> Void) {
        decisionHandler(navigationAction.request.url?.isFileURL == true ? .allow : .cancel)
    }

    private func esperar() async {
        if pronto { return }
        await withCheckedContinuation { esperando.append($0) }
    }

    /// Monta o payload do motor JS (ver o cabeçalho do curriculo.js). Igual ao MotorCurriculo.kt.
    func payload(_ curriculo: JSON, textosApp: Textos, previa: Bool, vaga: String? = nil) -> JSON {
        let idioma = Caminho.ler(curriculo, "meta.resumeLanguage").texto ?? "en"
        let pais = Caminho.ler(curriculo, "meta.countryCode").texto
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd"
        var p: [String: JSON] = [
            "resume": curriculo,
            "profiles": base.perfisJSON,
            "presets": base.presetsJSON,
            "labels": .object(base.textos(idioma).resume),
            "ui": .object(textosApp.ui),
            "previa": .bool(previa),
            "nomePais": .string(base.nomePais(pais, textosApp)),
            "hoje": .string(f.string(from: Date())),
        ]
        if let vaga { p["vaga"] = .string(vaga) }
        return .object(p)
    }

    func chamar(_ funcao: String, _ payload: JSON) async -> JSON {
        await esperar()
        let js = "Curriculo.chamar('\(funcao)', \(payload.textoJSON))"
        let texto: String? = await withCheckedContinuation { c in
            webView.evaluateJavaScript(js) { resultado, erro in
                if let erro { print("Curriculo: \(funcao): \(erro.localizedDescription)") }
                c.resume(returning: resultado as? String)
            }
        }
        let r = (try? JSON.ler(Data((texto ?? "{}").utf8))) ?? [:]
        if let e = r["erro"].texto { print("Curriculo: \(funcao): \(e)") }
        return r
    }

    /**
     PDF do que está renderizado (rode `chamar("renderizar")` com previa = false antes): páginas A4 ou Carta com
     a margem do modelo e texto real (selecionável, lido pelos ATS).
     */
    func gerarPdf(papel: String, margemMm: Double) -> Data {
        let pagina = papel == "Letter" ? CGRect(x: 0, y: 0, width: 612, height: 792) : CGRect(x: 0, y: 0, width: 595.28, height: 841.89)
        let margem = margemMm * 72 / 25.4
        let r = UIPrintPageRenderer()
        r.addPrintFormatter(webView.viewPrintFormatter(), startingAtPageAt: 0)
        r.setValue(NSValue(cgRect: pagina), forKey: "paperRect")
        r.setValue(NSValue(cgRect: pagina.insetBy(dx: margem, dy: margem)), forKey: "printableRect")
        let dados = NSMutableData()
        UIGraphicsBeginPDFContextToData(dados, pagina, nil)
        r.prepare(forDrawingPages: NSRange(location: 0, length: r.numberOfPages))
        for i in 0..<r.numberOfPages {
            UIGraphicsBeginPDFPage()
            r.drawPage(at: i, in: UIGraphicsGetPDFContextBounds())
        }
        UIGraphicsEndPDFContext()
        return dados as Data
    }
}

/// A WebView do motor dentro do SwiftUI.
struct VisaoMotor: UIViewRepresentable {
    let motor: MotorCurriculo
    func makeUIView(context: Context) -> WKWebView { motor.webView }
    func updateUIView(_ view: WKWebView, context: Context) {}
}

struct ItemAts: Identifiable {
    let id: String
    let nivel: String
    let texto: String
}

struct ResultadoAts {
    let pontuacao: Int
    let paginas: Int
    let itens: [ItemAts]

    init(_ j: JSON) {
        pontuacao = Int(j["pontuacao"]?.inteiro ?? 0)
        paginas = Int(j["paginas"]?.inteiro ?? 1)
        itens = j["itens"].lista.enumerated().map { i, x in ItemAts(id: "\(i)-\(x["id"].texto ?? "")", nivel: x["nivel"].texto ?? "", texto: x["texto"].texto ?? "") }
    }
}

struct ResultadoVaga {
    let percentual: Int
    let faltando: [String]
    let presentes: [String]

    init(_ j: JSON) {
        percentual = Int(j["percentual"]?.inteiro ?? 0)
        faltando = j["faltando"].textos
        presentes = j["presentes"].textos
    }
}

/// Cor da nota (igual ao corNota do Android).
func corNota(_ nota: Int) -> Color {
    nota >= 85 ? Color(red: 0.18, green: 0.49, blue: 0.2) : nota >= 60 ? Color(red: 0.7, green: 0.42, blue: 0) : Color(red: 0.78, green: 0.16, blue: 0.16)
}
