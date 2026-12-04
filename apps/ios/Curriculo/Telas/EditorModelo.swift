import CurriculoKit
import Foundation

/**
 Regras do editor genérico (shared/editor.json), iguais às do EditorViewModel.kt: quais seções e campos aparecem para
 o perfil do país e o preset da área, e como gravar no JSON.
 */
@MainActor
struct EditorModelo {
    let base: BaseCompartilhada
    let repositorio: RepositorioCurriculos
    let id: String

    var curriculo: JSON? { repositorio.obter(id) }

    func perfil(_ c: JSON) -> Perfil { base.perfil(Caminho.ler(c, "meta.country").texto) }
    func preset(_ c: JSON) -> Preset { base.preset(Caminho.ler(c, "meta.area").texto) }
    func idiomaCurriculo(_ c: JSON) -> String { Caminho.ler(c, "meta.resumeLanguage").texto ?? "en" }
    func textosCurriculo(_ c: JSON) -> Textos { base.textos(idiomaCurriculo(c)) }
    func nomePais(_ c: JSON, _ textos: Textos) -> String { base.nomePais(Caminho.ler(c, "meta.countryCode").texto ?? perfil(c).id, textos) }
    func secao(_ id: String) -> SecaoSpec? { base.editor.sections.first { $0.id == id } }

    func campoVisivel(_ campo: CampoSpec, _ c: JSON, item: JSON? = nil) -> Bool {
        if let pf = campo.profileField, perfil(c).campo(pf) == .hidden { return false }
        if !campo.presets.isEmpty, !campo.presets.contains(preset(c).id) { return false }
        if let h = campo.hiddenWhen, item?[h]?.booleano == true { return false }
        return true
    }

    private func extras(_ c: JSON) -> [String] { Caminho.ler(c, "meta.sections").textos }

    /// Cabeçalho, depois as seções na ordem do perfil (a mesma do PDF).
    func secoes(_ c: JSON) -> [SecaoSpec] {
        let ordem = ["header"] + OrdemSecoes.calcular(perfil(c).ordemSecoes, competenciasPrimeiro: preset(c).skillsFirst, nivel: Caminho.ler(c, "meta.level").texto)
        return base.editor.sections.filter { ordem.contains($0.id) && visivel($0, c) }.sorted { (ordem.firstIndex(of: $0.id) ?? 0) < (ordem.firstIndex(of: $1.id) ?? 0) }
    }

    private func visivel(_ s: SecaoSpec, _ c: JSON) -> Bool {
        if s.optional { return preset(c).sections.contains(s.id) || extras(c).contains(s.id) || !Caminho.ler(c, s.path ?? "").lista.isEmpty }
        if s.lista { return true }
        return s.fields.contains { campoVisivel($0, c) }
    }

    func secoesParaAdicionar(_ c: JSON) -> [SecaoSpec] { base.editor.sections.filter { $0.optional && !visivel($0, c) } }

    func adicionarSecao(_ secao: String) {
        repositorio.editar(id) { c in
            var l = extras(c)
            if !l.contains(secao) { l.append(secao) }
            return Caminho.gravar(c, "meta.sections", .de(l))
        }
    }

    func gravar(_ caminho: String, _ valor: JSON?) { repositorio.editar(id) { Caminho.gravar($0, caminho, valor) } }

    // MARK: Listas (experiência, formação…)

    func itens(_ c: JSON, _ s: SecaoSpec) -> [JSON] { Caminho.ler(c, s.path ?? "").lista.map { $0.objeto != nil ? $0 : [:] } }

    private func gravarLista(_ s: SecaoSpec, _ mudanca: @escaping (inout [JSON]) -> Void) {
        repositorio.editar(id) { c in
            var l = Caminho.ler(c, s.path ?? "").lista
            mudanca(&l)
            return Caminho.gravar(c, s.path ?? "", .array(l))
        }
    }

    func gravarItem(_ s: SecaoSpec, _ indice: Int, _ caminho: String, _ valor: JSON?) {
        gravarLista(s) { l in if l.indices.contains(indice) { l[indice] = Caminho.gravar(l[indice], caminho, valor) } }
    }

    /// Item novo no fim da lista; devolve o índice. Um item vazio ainda não sai no PDF.
    func novoItem(_ s: SecaoSpec) -> Int {
        let n = curriculo.map { itens($0, s).count } ?? 0
        gravarLista(s) { $0.append([:]) }
        return n
    }

    func removerItem(_ s: SecaoSpec, _ i: Int) { gravarLista(s) { l in if l.indices.contains(i) { l.remove(at: i) } } }
    func moverItem(_ s: SecaoSpec, _ de: Int, _ para: Int) {
        gravarLista(s) { l in if l.indices.contains(de), l.indices.contains(para) { l.insert(l.remove(at: de), at: para) } }
    }

    /// Itens vazios (criados e abandonados) saem ao voltar da tela do item.
    func limparVazios(_ s: SecaoSpec) {
        gravarLista(s) { l in l.removeAll { item in (item.objeto?.keys.filter { k in k != "key" } ?? []).isEmpty } }
    }

    func resumo(_ c: JSON, _ s: SecaoSpec, _ textos: Textos) -> String {
        if s.lista {
            let l = itens(c, s)
            if l.isEmpty { return textos.t("common.notSet") }
            let r = l.prefix(3).map { tituloItem($0, s, textos) }.filter { !$0.isEmpty }.joined(separator: " · ")
            return r.isEmpty ? textos.t("editor.items", ["n": l.count]) : r
        }
        if s.id == "summary" { return Caminho.ler(c, "basics.summary").texto.map { String($0.prefix(80)) } ?? textos.t("common.notSet") }
        let visiveis = s.fields.filter { campoVisivel($0, c) && $0.type != "bool" }
        return "\(visiveis.filter { Caminho.ler(c, $0.path) != nil }.count)/\(visiveis.count)"
    }

    func tituloItem(_ item: JSON, _ s: SecaoSpec, _ textos: Textos) -> String {
        guard let k = s.itemTitle else { return "" }
        if s.id == "languages" { return item[k].texto.map { base.nomeIdioma($0, em: textos.idioma) } ?? "" }
        return item[k].texto ?? item[k].textos.joined(separator: ", ")
    }

    func subtituloItem(_ item: JSON, _ s: SecaoSpec, _ textos: Textos) -> String {
        guard let k = s.itemSubtitle else { return "" }
        if s.id == "languages" { return item[k].texto.map { textos.t("fluency.\($0)") } ?? "" }
        var datas = ""
        if s.itemDates.count == 3 {
            let fim = item[s.itemDates[2]].booleano == true ? textos.t("present") : mesAno(item[s.itemDates[1]].texto)
            datas = [mesAno(item[s.itemDates[0]].texto), fim].compactMap { $0 }.joined(separator: " – ")
        }
        return [item[k].texto ?? item[k].textos.joined(separator: ", "), datas].filter { !$0.isEmpty }.joined(separator: " · ")
    }
}

/// "2022-03" → "03/2022"
func mesAno(_ v: String?) -> String? {
    guard let v else { return nil }
    let p = v.split(separator: "-")
    return p.count >= 2 ? "\(p[1])/\(p[0])" : v
}
