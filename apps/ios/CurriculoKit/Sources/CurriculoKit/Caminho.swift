import Foundation

/**
 Caminhos do editor (shared/editor.json) sobre o JSON do currículo: "basics.location.city",
 "basics.profiles[network=LinkedIn].url" (o item da lista com network = LinkedIn; criado ao gravar).
 Mesma sintaxe e regras do Caminho.kt. `gravar` devolve um valor novo.
 */
public enum Caminho {
    private struct Passo {
        let chave: String
        let filtro: (String, String)?
    }

    private static func passos(_ caminho: String) -> [Passo] {
        caminho.split(separator: ".", omittingEmptySubsequences: false).map { parte in
            let p = String(parte)
            guard p.hasSuffix("]"), let a = p.firstIndex(of: "["), let igual = p[a...].firstIndex(of: "=") else { return Passo(chave: p, filtro: nil) }
            let chave = String(p[..<a])
            let k = String(p[p.index(after: a)..<igual])
            let v = String(p[p.index(after: igual)..<p.index(before: p.endIndex)])
            return Passo(chave: chave, filtro: (k, v))
        }
    }

    public static func ler(_ raiz: JSON?, _ caminho: String) -> JSON? {
        var atual = raiz
        for p in passos(caminho) {
            guard let filho = atual?[p.chave] else { return nil }
            if let (k, v) = p.filtro {
                atual = filho.lista.first { $0[k].texto == v }
            } else {
                atual = filho
            }
        }
        return atual
    }

    /// `valor` nulo, .null, texto vazio ou lista vazia remove a chave (o arquivo fica limpo).
    public static func gravar(_ raiz: JSON, _ caminho: String, _ valor: JSON?) -> JSON {
        .object(gravar(raiz.objeto ?? [:], passos(caminho)[...], limpar(valor)))
    }

    private static func limpar(_ v: JSON?) -> JSON? {
        switch v {
        case nil, .null?: nil
        case .string(let s)? where s.isEmpty: nil
        case .array(let a)? where a.isEmpty: nil
        default: v
        }
    }

    private static func gravar(_ obj: [String: JSON], _ passos: ArraySlice<Passo>, _ valor: JSON?) -> [String: JSON] {
        guard let p = passos.first else { return obj }
        let resto = passos.dropFirst()
        var m = obj
        guard let (k, v) = p.filtro else {
            if resto.isEmpty {
                m[p.chave] = valor
            } else {
                let novo = gravar(obj[p.chave]?.objeto ?? [:], resto, valor)
                m[p.chave] = novo.isEmpty ? nil : .object(novo)
            }
            return m
        }
        var itens = obj[p.chave]?.lista ?? []
        let i = itens.firstIndex { $0[k].texto == v }
        let base: [String: JSON] = i.flatMap { itens[$0].objeto } ?? [k: .string(v)]
        let novo: [String: JSON] = resto.isEmpty ? (valor?.objeto ?? base) : gravar(base, resto, valor)
        // Item que ficou só com o filtro (ex.: LinkedIn sem URL) sai da lista.
        let vazio = novo.keys.allSatisfy { $0 == k }
        if let i {
            if vazio { itens.remove(at: i) } else { itens[i] = .object(novo) }
        } else if !vazio {
            itens.append(.object(novo))
        }
        m[p.chave] = itens.isEmpty ? nil : .array(itens)
        return m
    }
}
