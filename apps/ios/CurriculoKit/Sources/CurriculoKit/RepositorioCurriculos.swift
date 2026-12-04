import Combine
import Foundation

public extension JSON {
    var idCurriculo: String { self["id"].texto ?? "" }
    var atualizadoEm: Int64 { self["updatedAt"]?.inteiro ?? 0 }
}

/**
 Currículos como JSON (compatível com JSON Resume, mais "meta" e "personal"), um arquivo por currículo em
 Application Support/curriculos/. Nada sai do aparelho. Mesmo formato e regras do RepositorioCurriculos.kt:
 o backup de um sistema abre no outro.
 */
@MainActor
public final class RepositorioCurriculos: ObservableObject {
    @Published public private(set) var todos: [JSON] = []
    private let pasta: URL
    private var pendentes: [String: Task<Void, Never>] = [:]

    public init(pasta: URL? = nil) {
        let base = pasta ?? FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("curriculos")
        try? FileManager.default.createDirectory(at: base, withIntermediateDirectories: true)
        self.pasta = base
        carregar()
    }

    private func arquivo(_ id: String) -> URL { pasta.appendingPathComponent("\(id).json") }

    public func carregar() {
        let urls = (try? FileManager.default.contentsOfDirectory(at: pasta, includingPropertiesForKeys: nil)) ?? []
        todos = ordenar(urls.filter { $0.pathExtension == "json" }.compactMap { try? JSON.ler(Data(contentsOf: $0)) }.filter { $0.objeto != nil })
    }

    private func ordenar(_ l: [JSON]) -> [JSON] { l.sorted { $0.atualizadoEm > $1.atualizadoEm } }

    public func obter(_ id: String) -> JSON? { todos.first { $0.idCurriculo == id } }

    private func gravarArquivo(_ c: JSON) {
        // Gravação atômica (arquivo temporário + troca).
        try? c.dados().write(to: arquivo(c.idCurriculo), options: .atomic)
    }

    @discardableResult
    public func salvar(_ curriculo: JSON) -> JSON {
        let c = Caminho.gravar(curriculo, "updatedAt", .int(agoraMs()))
        gravarArquivo(c)
        todos = ordenar(todos.filter { $0.idCurriculo != c.idCurriculo } + [c])
        return c
    }

    /**
     Edição do editor: aplica `mudanca` na memória na hora (todas as telas veem o mesmo estado) e grava no disco
     600 ms depois da última mudança. Chame `gravarPendentes` quando o app vai para segundo plano.
     */
    public func editar(_ id: String, _ mudanca: (JSON) -> JSON) {
        guard let atual = obter(id) else { return }
        let novo = Caminho.gravar(mudanca(atual), "updatedAt", .int(agoraMs()))
        todos = todos.map { $0.idCurriculo == id ? novo : $0 }
        pendentes[id]?.cancel()
        pendentes[id] = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 600_000_000)
            guard !Task.isCancelled, let self else { return }
            self.pendentes[id] = nil
            if let c = self.obter(id) { self.gravarArquivo(c) }
        }
    }

    public func gravarPendentes() {
        for (id, t) in pendentes {
            t.cancel()
            if let c = obter(id) { gravarArquivo(c) }
        }
        pendentes = [:]
    }

    public func excluir(_ id: String) {
        pendentes[id]?.cancel()
        pendentes[id] = nil
        try? FileManager.default.removeItem(at: arquivo(id))
        todos.removeAll { $0.idCurriculo == id }
    }

    @discardableResult
    public func duplicar(_ id: String, sufixo: String) -> JSON? {
        guard let original = obter(id) else { return nil }
        let titulo = Caminho.ler(original, "meta.title").texto ?? Caminho.ler(original, "basics.name").texto ?? ""
        var c = Caminho.gravar(original, "id", .string(Self.novoId()))
        c = Caminho.gravar(c, "createdAt", .int(agoraMs()))
        c = Caminho.gravar(c, "meta.title", .string("\(titulo) (\(sufixo))".trimmingCharacters(in: .whitespaces)))
        return salvar(c)
    }

    /// Backup: {"app":"curriculo-ats","versao":1,"curriculos":[...]}
    public func backup() -> Data { JSON.object(["app": "curriculo-ats", "versao": 1, "curriculos": .array(todos)]).dados(bonito: true) }

    /// Aceita o backup do app (Android ou iOS) ou um único JSON Resume. Devolve quantos entraram.
    @discardableResult
    public func importar(_ dados: Data) -> Int {
        guard let raiz = try? JSON.ler(dados) else { return 0 }
        let itens: [JSON]
        if let l = raiz["curriculos"]?.lista { itens = l.filter { $0.objeto != nil } }
        else if raiz["basics"] != nil { itens = [raiz] }
        else { itens = [] }
        for item in itens {
            var c = item
            if c.idCurriculo.isEmpty || obter(c.idCurriculo) != nil { c = Caminho.gravar(c, "id", .string(Self.novoId())) }
            if Caminho.ler(c, "schemaVersion") == nil { c = Caminho.gravar(c, "schemaVersion", "1.0") }
            salvar(c)
        }
        return itens.count
    }

    public static func novoId() -> String { UUID().uuidString.lowercased() }
}
