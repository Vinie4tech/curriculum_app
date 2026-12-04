import XCTest
@testable import CurriculoKit

/// Mesmas regras dos testes do Android e do gate (tools/render-gate): a base única é lida de ../../shared.
final class CurriculoKitTests: XCTestCase {
    private static let shared = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
        .appendingPathComponent("../../../../../shared").standardized

    func testCaminhoComFiltro() {
        var c: JSON = [:]
        c = Caminho.gravar(c, "basics.profiles[network=LinkedIn].url", "https://linkedin.com/in/x")
        XCTAssertEqual(Caminho.ler(c, "basics.profiles[network=LinkedIn].url")?.texto, "https://linkedin.com/in/x")
        c = Caminho.gravar(c, "basics.profiles[network=LinkedIn].url", "")
        XCTAssertNil(Caminho.ler(c, "basics.profiles"))
        XCTAssertNil(c["basics"])
    }

    func testOrdemSecoes() {
        let base = ["summary", "work", "education", "skills"]
        XCTAssertEqual(OrdemSecoes.calcular(base, competenciasPrimeiro: true, nivel: "mid"), ["summary", "skills", "work", "education"])
        XCTAssertEqual(OrdemSecoes.calcular(base, competenciasPrimeiro: false, nivel: "student"), ["summary", "education", "work", "skills"])
    }

    func testBaseEPerfis() throws {
        let base = try BaseCompartilhada(pasta: Self.shared)
        XCTAssertEqual(base.pais("DE").perfil.id, "DACH")
        XCTAssertEqual(base.perfil("US").campo("photo"), .hidden)
        XCTAssertEqual(base.textos("pt-PT").t("section.work").isEmpty, false)
        let novo = FabricaCurriculo.novo(pais: base.pais("BR"), idioma: "pt-BR", preset: base.preset("it"), nivel: "junior", textosCurriculo: base.textos("pt-BR"), titulo: "T")
        XCTAssertEqual(Caminho.ler(novo, "meta.country")?.texto, "BR")
        XCTAssertEqual(Caminho.ler(novo, "basics.location.countryCode")?.texto, "BR")
    }

    func testIdiomas() {
        XCTAssertEqual(Idiomas.resolver(linguagem: "pt", regiao: "PT"), "pt-PT")
        XCTAssertEqual(Idiomas.resolver(linguagem: "pt", regiao: "BR"), "pt-BR")
        XCTAssertEqual(Idiomas.resolver(linguagem: "sv", regiao: "SE"), "en")
        XCTAssertEqual(Idiomas.cadeia("pt-PT"), ["pt-PT", "pt-BR", "en"])
    }

    func testJSONMantemInteiros() throws {
        let j = try JSON.ler(Data(#"{"updatedAt":1796409282021,"x":1.5,"b":true}"#.utf8))
        XCTAssertEqual(j["updatedAt"], .int(1796409282021))
        XCTAssertTrue(j.textoJSON.contains("1796409282021"))
        XCTAssertEqual(j["b"], .bool(true))
    }
}
