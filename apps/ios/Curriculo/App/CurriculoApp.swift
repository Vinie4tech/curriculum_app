import SwiftUI
import CurriculoKit

/// Estado do app inteiro: base única, currículos, preferências, anúncios e métricas.
@MainActor
final class AppModelo: ObservableObject {
    let base: BaseCompartilhada
    let repositorio = RepositorioCurriculos()
    let preferencias = Preferencias()
    let metricas: Metricas
    let anuncios: Anuncios
    @Published var caminho: [Rota] = []

    init() {
        let pasta = Bundle.main.url(forResource: "shared", withExtension: nil)!
        // A base vem dentro do app: falhar aqui é erro de build, não de uso.
        base = try! BaseCompartilhada(pasta: pasta)
        metricas = MetricasFirebase.configurar()
        anuncios = Anuncios(config: .atual, metricas: metricas)
        #if DEBUG
        carregarCurriculoDaLoja()
        #endif
    }

    #if DEBUG
    /// `-lojaCurriculo <arquivo.json>`: capturas da App Store (CurriculoUITests/LojaTests). Troca todos os currículos
    /// do aparelho por este (o simulador lê o arquivo direto do Mac). Só no Debug.
    private func carregarCurriculoDaLoja() {
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-lojaCurriculo"), i + 1 < args.count,
              let dados = FileManager.default.contents(atPath: args[i + 1]), let cv = try? JSON.ler(dados) else { return }
        for c in repositorio.todos { repositorio.excluir(c.idCurriculo) }
        repositorio.salvar(cv)
    }
    #endif
}

enum Rota: Hashable {
    case ajustes
    case criar
    case editor(String)
    case secao(String, String)
    case item(String, String, Int)
    case config(String)
    case previa(String)
}

@main
struct CurriculoApp: App {
    @Environment(\.scenePhase) private var fase
    @StateObject private var modelo = AppModelo()

    var body: some Scene {
        WindowGroup {
            RaizView()
                .environmentObject(modelo)
                .environmentObject(modelo.repositorio)
                .environmentObject(modelo.preferencias)
                .environmentObject(modelo.anuncios)
                .task { await modelo.anuncios.consentirEInicializar() }
        }
        .onChange(of: fase) { nova in
            switch nova {
            case .active: Task { await modelo.anuncios.consentirEInicializar() }
            case .background:
                modelo.repositorio.gravarPendentes()
                modelo.anuncios.foiParaSegundoPlano()
            default: break
            }
        }
    }
}

struct RaizView: View {
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var preferencias: Preferencias

    var body: some View {
        let textos = modelo.base.textos(preferencias.idiomaEfetivo)
        NavigationStack(path: $modelo.caminho) {
            InicioTela()
                .navigationDestination(for: Rota.self) { rota in
                    switch rota {
                    case .ajustes: AjustesTela()
                    case .criar: CriarTela()
                    case .editor(let id): EditorTela(id: id)
                    case .secao(let id, let s): SecaoTela(id: id, secaoId: s)
                    case .item(let id, let s, let i): ItemTela(id: id, secaoId: s, indice: i)
                    case .config(let id): ConfigTela(id: id)
                    case .previa(let id): PreviaTela(id: id)
                    }
                }
        }
        .environment(\.textos, textos)
        .environment(\.layoutDirection, textos.rtl ? .rightToLeft : .leftToRight)
        .environment(\.locale, textos.locale)
        .preferredColorScheme(preferencias.aparencia.esquema)
    }
}

extension View {
    /// Banner abaixo do conteúdo (lista, ajustes e editor).
    func comBanner(se mostrar: Bool = true) -> some View {
        modifier(RodapeBanner(mostrar: mostrar))
    }
}

/// O safeAreaInset sobe junto com o teclado: com o teclado aberto o banner sai, para nunca ficar colado aos campos.
private struct RodapeBanner: ViewModifier {
    let mostrar: Bool
    @State private var teclado = false

    func body(content: Content) -> some View {
        content
            .safeAreaInset(edge: .bottom, spacing: 0) { if mostrar && !teclado { BannerAnuncio() } }
            .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in teclado = true }
            .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in teclado = false }
    }
}
