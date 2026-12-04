import XCTest

/**
 Capturas reais do app para a App Store, uma série por versão de textos (store/textos), as mesmas 5 cenas do
 store/screenshots/capturar.py (Android): 1 prévia · 2 verificação ATS · 3 comparação com a vaga ·
 4 país/idioma/modelo · 5 visão geral do editor. Rode pelo tools/loja/capturas-ios.mjs, um aparelho por vez.
   LOJA_MANIFESTO  JSON { "<chave>": { "curriculo": arquivo, "idioma": tag do app, "locale": "pt-BR", "vaga": texto } }
   LOJA_SHARED     pasta shared/ (textos da interface, para achar os botões em cada idioma)
   LOJA_SAIDA      pasta de saída no Mac: <saida>/<chave>/{1..5}.png
   LOJA_CHAVES     opcional: só estas chaves (separadas por vírgula)
 */
@MainActor
final class LojaTests: XCTestCase {
    private let env = ProcessInfo.processInfo.environment

    override func setUp() { continueAfterFailure = false }

    /// Textos da interface com a mesma cadeia do app: en → (pt-BR para pt-PT) → idioma.
    private func textos(_ idioma: String) throws -> [String: String] {
        let pasta = URL(fileURLWithPath: try XCTUnwrap(env["LOJA_SHARED"], "defina LOJA_SHARED")).appendingPathComponent("i18n")
        var r: [String: String] = [:]
        for t in ["en", idioma == "pt-PT" ? "pt-BR" : nil, idioma].compactMap({ $0 }) {
            let json = try JSONSerialization.jsonObject(with: Data(contentsOf: pasta.appendingPathComponent("\(t).json"))) as? [String: Any]
            for (k, v) in (json?["ui"] as? [String: String]) ?? [:] { r[k] = v }
        }
        return r
    }

    private func capturar(_ chave: String, _ n: Int, espera: UInt32 = 1) throws {
        sleep(espera)
        let pasta = URL(fileURLWithPath: try XCTUnwrap(env["LOJA_SAIDA"], "defina LOJA_SAIDA")).appendingPathComponent(chave)
        try FileManager.default.createDirectory(at: pasta, withIntermediateDirectories: true)
        try XCUIScreen.main.screenshot().pngRepresentation.write(to: pasta.appendingPathComponent("\(n).png"))
    }

    /// Arrasta devagar (sem inércia) até o elemento ficar logo abaixo da barra de navegação.
    private func subirAte(_ app: XCUIApplication, _ alvo: XCUIElement, topo: CGFloat) {
        for _ in 0..<4 {
            let sobra = alvo.frame.minY - topo
            if abs(sobra) < 40 { return }
            let janela = app.windows.firstMatch.frame
            let inicio = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0)).withOffset(CGVector(dx: 0, dy: janela.height * 0.75))
            let fim = inicio.withOffset(CGVector(dx: 0, dy: -min(sobra, janela.height * 0.6)))
            inicio.press(forDuration: 0.1, thenDragTo: fim, withVelocity: .slow, thenHoldForDuration: 0.4)
        }
    }

    func testCenasDaLoja() throws {
        let manifesto = try XCTUnwrap(env["LOJA_MANIFESTO"], "defina LOJA_MANIFESTO")
        let series = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: URL(fileURLWithPath: manifesto))) as? [String: [String: String]])
        let so = env["LOJA_CHAVES"].map { Set($0.split(separator: ",").map(String.init)) }
        for chave in series.keys.sorted() where so?.contains(chave) ?? true {
            let s = series[chave]!
            try XCTContext.runActivity(named: chave) { _ in try serie(chave, s) }
        }
    }

    private func serie(_ chave: String, _ s: [String: String]) throws {
        let idioma = s["idioma"]!, locale = s["locale"]!
        let t = try textos(idioma)
        let app = XCUIApplication()
        app.launchArguments = ["-semAnuncios", "-lojaCurriculo", s["curriculo"]!, "-idiomaApp", idioma, "-aparencia", "clara",
                               "-AppleLanguages", "(\(locale))", "-AppleLocale", locale.replacingOccurrences(of: "-", with: "_")]
        app.launch()
        defer { app.terminate() }

        // Início → editor (o único currículo da lista).
        let celula = app.cells.firstMatch
        XCTAssertTrue(celula.waitForExistence(timeout: 20), "\(chave): lista vazia")
        celula.tap()
        let previa = app.buttons[t["editor.preview"]!]
        XCTAssertTrue(previa.waitForExistence(timeout: 10), "\(chave): editor")
        try capturar(chave, 5)

        // País, idioma e modelo (a primeira linha do editor: "🇧🇷 Brasil · Português · Clássico").
        app.buttons.matching(NSPredicate(format: "label CONTAINS %@", " · ")).firstMatch.tap()
        XCTAssertTrue(app.navigationBars[t["editor.settings"]!].waitForExistence(timeout: 10), "\(chave): configurações")
        try capturar(chave, 4)
        app.navigationBars.buttons.element(boundBy: 0).tap()

        // Prévia: a WebView pagina o currículo depois de aparecer.
        XCTAssertTrue(previa.waitForExistence(timeout: 10))
        previa.tap()
        XCTAssertTrue(app.buttons[t["preview.share"]!].waitForExistence(timeout: 20), "\(chave): prévia")
        try capturar(chave, 1, espera: 5)

        // Verificação ATS: pelo texto ("ATS  98"), porque em árabe a ordem das abas inverte.
        app.segmentedControls.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", t["ats.title"]!)).firstMatch.tap()
        try capturar(chave, 2, espera: 2)

        // Comparação com a vaga: digita, compara e deixa o resultado logo abaixo do título da seção.
        let campo = app.descendants(matching: .any).matching(NSPredicate(format: "elementType == %d OR elementType == %d",
            XCUIElement.ElementType.textView.rawValue, XCUIElement.ElementType.textField.rawValue)).firstMatch
        for _ in 0..<6 where !(campo.exists && campo.isHittable) { app.swipeUp() }
        campo.tap()
        campo.typeText(s["vaga"]!)
        let comparar = app.buttons[t["ats.job.compare"]!]
        if !comparar.isHittable { app.swipeUp() }
        comparar.tap()
        sleep(2)
        let titulo = app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", t["ats.job.title"]!)).firstMatch
        XCTAssertTrue(titulo.waitForExistence(timeout: 5), "\(chave): seção da vaga")
        subirAte(app, titulo, topo: app.navigationBars.firstMatch.frame.maxY + 16)
        try capturar(chave, 3, espera: 2)
    }
}
