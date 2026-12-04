import Foundation

/**
 JSON sem tipo fixo: o currículo é editado por caminhos (`Caminho`), como o JsonObject do Android.
 Inteiros ficam separados de decimais para `createdAt`/`updatedAt` (milissegundos) voltarem iguais ao arquivo.
 */
public enum JSON: Codable, Equatable, Hashable, Sendable {
    case null
    case bool(Bool)
    case int(Int64)
    case double(Double)
    case string(String)
    case array([JSON])
    case object([String: JSON])

    public init(from decoder: Decoder) throws {
        let c = try decoder.singleValueContainer()
        if c.decodeNil() { self = .null }
        else if let b = try? c.decode(Bool.self) { self = .bool(b) }
        else if let i = try? c.decode(Int64.self) { self = .int(i) }
        else if let d = try? c.decode(Double.self) { self = .double(d) }
        else if let s = try? c.decode(String.self) { self = .string(s) }
        else if let a = try? c.decode([JSON].self) { self = .array(a) }
        else { self = .object(try c.decode([String: JSON].self)) }
    }

    public func encode(to encoder: Encoder) throws {
        var c = encoder.singleValueContainer()
        switch self {
        case .null: try c.encodeNil()
        case .bool(let b): try c.encode(b)
        case .int(let i): try c.encode(i)
        case .double(let d): try c.encode(d)
        case .string(let s): try c.encode(s)
        case .array(let a): try c.encode(a)
        case .object(let o): try c.encode(o)
        }
    }

    public static func ler(_ dados: Data) throws -> JSON { try JSONDecoder().decode(JSON.self, from: dados) }

    public func dados(bonito: Bool = false) -> Data {
        let e = JSONEncoder()
        e.outputFormatting = bonito ? [.sortedKeys, .prettyPrinted, .withoutEscapingSlashes] : [.sortedKeys, .withoutEscapingSlashes]
        return (try? e.encode(self)) ?? Data("null".utf8)
    }

    public var textoJSON: String { String(decoding: dados(), as: UTF8.self) }

    // MARK: Leitura tolerante (iguais às extensões do Json.kt)

    public var texto: String? {
        switch self {
        case .string(let s): s
        case .int(let i): String(i)
        case .double(let d): String(d)
        case .bool(let b): String(b)
        default: nil
        }
    }
    public var booleano: Bool? { if case .bool(let b) = self { b } else { nil } }
    public var inteiro: Int64? {
        switch self {
        case .int(let i): i
        case .double(let d): Int64(d)
        default: nil
        }
    }
    public var objeto: [String: JSON]? { if case .object(let o) = self { o } else { nil } }
    public var lista: [JSON] { if case .array(let a) = self { a } else { [] } }
    public var textos: [String] { lista.compactMap(\.texto) }

    public subscript(chave: String) -> JSON? { objeto?[chave] }
}

public extension Optional where Wrapped == JSON {
    var texto: String? { self?.texto }
    var booleano: Bool? { self?.booleano }
    var objeto: [String: JSON]? { self?.objeto }
    var lista: [JSON] { self?.lista ?? [] }
    var textos: [String] { self?.textos ?? [] }
}

extension JSON: ExpressibleByStringLiteral, ExpressibleByBooleanLiteral, ExpressibleByIntegerLiteral, ExpressibleByArrayLiteral, ExpressibleByDictionaryLiteral, ExpressibleByNilLiteral {
    public init(stringLiteral v: String) { self = .string(v) }
    public init(booleanLiteral v: Bool) { self = .bool(v) }
    public init(integerLiteral v: Int64) { self = .int(v) }
    public init(arrayLiteral v: JSON...) { self = .array(v) }
    public init(dictionaryLiteral v: (String, JSON)...) { self = .object(Dictionary(v, uniquingKeysWith: { $1 })) }
    public init(nilLiteral: ()) { self = .null }
}

public extension JSON {
    static func de(_ s: String?) -> JSON { s.map { .string($0) } ?? .null }
    static func de(_ b: Bool?) -> JSON { b.map { .bool($0) } ?? .null }
    static func de(_ l: [String]) -> JSON { .array(l.map { .string($0) }) }
}

/// Milissegundos desde 1970, como no Android.
public func agoraMs() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }
