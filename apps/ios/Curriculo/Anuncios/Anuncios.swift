import AppTrackingTransparency
import Foundation
import GoogleMobileAds
import UIKit
import UserMessagingPlatform

/// Frequência dos anúncios de tela cheia (as mesmas regras do RegrasTelaCheia.kt). Devolve o motivo de não exibir.
enum RegrasTelaCheia {
    static let intervalo: TimeInterval = 3 * 60
    static let maximoPorSessao = 2
    static let ausenciaMinima: TimeInterval = 60
    static let livre: TimeInterval = 24 * 3600

    static func bloqueio(pronto: Bool, pessoaNova: Bool, livre: Bool, desdeUltima: TimeInterval?, exibidosNaSessao: Int) -> String? {
        if livre { return "sem_anuncios_24h" }
        if !pronto { return "nao_pronto" }
        if pessoaNova { return "pessoa_nova" }
        if exibidosNaSessao >= maximoPorSessao { return "limite_sessao" }
        if let d = desdeUltima, d < intervalo { return "intervalo" }
        return nil
    }
}

/**
 Google Mobile Ads + UMP, no mesmo desenho do Busão e do Android:
 1. UMP: requestConsentInfoUpdate → loadAndPresentIfRequired; 2. ATT depois do UMP; 3. MobileAds.start só se canRequestAds;
 4. "Privacidade e anúncios" nos ajustes quando o UMP exigir.
 Banner na lista e nos ajustes (sem unidade nativa); nativo na lista; nunca no editor. Intersticial na volta do
 compartilhamento do PDF; App Open na volta ao app depois de 1 min fora. Intersticial premiado só a pedido: 24 h sem anúncios.
 */
@MainActor
final class Anuncios: NSObject, ObservableObject, FullScreenContentDelegate, NativeAdLoaderDelegate, NativeAdDelegate {
    @Published private(set) var prontos = false
    @Published private(set) var exigeOpcoesPrivacidade = false
    @Published private(set) var nativo: NativeAd?
    @Published private(set) var livreAte: Date?
    @Published private(set) var premiadoDisponivel = false

    let habilitado: Bool
    let unidadeBanner: String
    private let unidadeIntersticial: String
    private let unidadeNativa: String
    private let unidadeAppOpen: String
    private let unidadePremiado: String
    private let metricas: Metricas
    private let defaults = UserDefaults.standard

    private var iniciado = false
    private var consentindo = false
    private var intersticial: InterstitialAd?
    private var appOpen: AppOpenAd?
    private var premiado: RewardedInterstitialAd?
    private var carregador: AdLoader?
    private var nativoCarregadoEm: Date?
    private var nativoImpressoEm: Date?
    private var telaCheia = false
    private var ignorarProximaVolta = false
    private var foraDesde: Date?
    private var ultimaExibicao: Date?
    private var exibidosNaSessao = 0
    private let sessao: Int
    private var posicaoAtual = ""
    private var aoTerminarPremiado: ((Bool) -> Void)?
    private var premiadoLiberaSeFalhar = false
    private var ganhouPremio = false

    init(config: ConfigApp, metricas: Metricas) {
        #if DEBUG
        // `-semAnuncios`: capturas das lojas sem consentimento nem anúncios (só no Debug).
        habilitado = !ProcessInfo.processInfo.arguments.contains("-semAnuncios")
        #else
        habilitado = true
        #endif
        unidadeBanner = config.banner
        unidadeIntersticial = config.intersticial
        unidadeNativa = config.nativo
        unidadeAppOpen = config.appOpen
        unidadePremiado = config.premiado
        self.metricas = metricas
        sessao = defaults.integer(forKey: "anuncios.sessoes") + 1
        defaults.set(sessao, forKey: "anuncios.sessoes")
        if let ate = defaults.object(forKey: "anuncios.livreAte") as? Date, ate > Date() { livreAte = ate }
        super.init()
    }

    private var consentimento: ConsentInformation { ConsentInformation.shared }
    private var livre: Bool { (livreAte ?? .distantPast) > Date() }
    /// Banner e nativo: SDK pronto e fora das 24 h sem anúncios.
    var exibir: Bool { prontos && !livre }
    var usaNativo: Bool { habilitado && !unidadeNativa.isEmpty }
    var ofereceSemAnuncios: Bool { habilitado && !unidadePremiado.isEmpty }
    /// Quem já usava o app antes (versão Cordova ou nativa) não é pessoa nova.
    private var pessoaNova: Bool { sessao <= 1 }

    // MARK: Consentimento e início

    /// Chamado quando a cena fica ativa (o formulário e o ATT só aparecem com o app em primeiro plano).
    func consentirEInicializar() async {
        voltouAoPrimeiroPlano()
        guard habilitado else { metricas.consentimento(anunciosPermitidos: false); return }
        guard !consentindo else { return }
        consentindo = true
        defer { consentindo = false }
        metricas.consentimento(anunciosPermitidos: consentimento.canRequestAds)
        if consentimento.canRequestAds { await iniciar() }
        do {
            try await consentimento.requestConsentInfoUpdate(with: RequestParameters())
            if let tela = Self.telaNoTopo() { try await ConsentForm.loadAndPresentIfRequired(from: tela) }
        } catch {
            print("CurriculoAds: consentimento: \(error.localizedDescription)")
        }
        exigeOpcoesPrivacidade = consentimento.privacyOptionsRequirementStatus == .required
        metricas.consentimento(anunciosPermitidos: consentimento.canRequestAds)
        if consentimento.canRequestAds { await iniciar() }
    }

    func mostrarOpcoesPrivacidade() async {
        guard let tela = Self.telaNoTopo() else { return }
        do { try await ConsentForm.presentPrivacyOptionsForm(from: tela) } catch { print("CurriculoAds: privacidade: \(error.localizedDescription)") }
        exigeOpcoesPrivacidade = consentimento.privacyOptionsRequirementStatus == .required
        metricas.consentimento(anunciosPermitidos: consentimento.canRequestAds)
        prontos = iniciado && consentimento.canRequestAds
    }

    private func iniciar() async {
        guard !iniciado else { return }
        iniciado = true
        if ATTrackingManager.trackingAuthorizationStatus == .notDetermined {
            _ = await ATTrackingManager.requestTrackingAuthorization()
        }
        _ = await MobileAds.shared.start()
        prontos = consentimento.canRequestAds
        guard prontos else { return }
        carregarNativo()
        await carregarIntersticial()
        await carregarAppOpen()
        await carregarPremiado()
    }

    // MARK: Medição

    private func registrar(_ nome: String, formato: String, posicao: String, _ extras: [String: Any] = [:]) {
        metricas.evento("anuncio_\(nome)", ["formato": formato, "posicao": posicao].merging(extras) { $1 })
    }

    func registrarPagamento(formato: String, posicao: String, valor: AdValue) {
        let precisao = switch valor.precision {
        case .estimated: "ESTIMATED"
        case .publisherProvided: "PUBLISHER_PROVIDED"
        case .precise: "PRECISE"
        default: "UNKNOWN"
        }
        registrar("receita", formato: formato, posicao: posicao, ["valor_estimado": valor.value.doubleValue, "moeda": valor.currencyCode, "precisao": precisao])
    }

    private func desdeUltima() -> TimeInterval? { ultimaExibicao.map { Date().timeIntervalSince($0) } }

    // MARK: Intersticial (depois de exportar)

    private func carregarIntersticial() async {
        guard prontos, intersticial == nil else { return }
        do {
            let ad = try await InterstitialAd.load(with: unidadeIntersticial, request: Request())
            ad.fullScreenContentDelegate = self
            intersticial = ad
        } catch { print("CurriculoAds: intersticial: \(error.localizedDescription)") }
    }

    /// Ponto natural de transição: a pessoa voltou do compartilhamento do PDF.
    func talvezMostrarIntersticial(posicao: String) {
        guard habilitado else { return }
        func oportunidade(_ r: String) { registrar("oportunidade", formato: "interstitial", posicao: posicao, ["resultado": r]) }
        if let motivo = RegrasTelaCheia.bloqueio(pronto: prontos && !telaCheia, pessoaNova: pessoaNova, livre: livre, desdeUltima: desdeUltima(), exibidosNaSessao: exibidosNaSessao) {
            return oportunidade(motivo)
        }
        guard let ad = intersticial, let tela = Self.telaNoTopo() else {
            oportunidade("sem_anuncio")
            Task { await carregarIntersticial() }
            return
        }
        oportunidade("exibido")
        intersticial = nil
        exibindo(posicao)
        ad.present(from: tela)
    }

    private func exibindo(_ posicao: String) {
        ultimaExibicao = Date()
        exibidosNaSessao += 1
        telaCheia = true
        posicaoAtual = posicao
    }

    // MARK: App Open (volta ao app)

    private func carregarAppOpen() async {
        guard prontos, !unidadeAppOpen.isEmpty, appOpen == nil else { return }
        do {
            let ad = try await AppOpenAd.load(with: unidadeAppOpen, request: Request())
            ad.fullScreenContentDelegate = self
            appOpen = ad
        } catch { print("CurriculoAds: app open: \(error.localizedDescription)") }
    }

    func foiParaSegundoPlano() {
        if !telaCheia { foraDesde = Date() }
    }

    private func voltouAoPrimeiroPlano() {
        let desde = foraDesde
        foraDesde = nil
        if livreAte != nil && !livre { livreAte = nil }
        let voltaDeAnuncio = ignorarProximaVolta
        ignorarProximaVolta = false
        // Ausência curta (compartilhar o PDF, notificação) não é oportunidade.
        guard let desde, !telaCheia, habilitado, !unidadeAppOpen.isEmpty, Date().timeIntervalSince(desde) >= RegrasTelaCheia.ausenciaMinima else { return }
        func oportunidade(_ r: String) { registrar("oportunidade", formato: "app_open", posicao: "volta_ao_app", ["resultado": r]) }
        if let motivo = RegrasTelaCheia.bloqueio(pronto: prontos && !voltaDeAnuncio, pessoaNova: pessoaNova, livre: livre, desdeUltima: desdeUltima(), exibidosNaSessao: exibidosNaSessao) {
            return oportunidade(motivo)
        }
        guard let ad = appOpen, let tela = Self.telaNoTopo() else {
            oportunidade("sem_anuncio")
            Task { await carregarAppOpen() }
            return
        }
        oportunidade("exibido")
        appOpen = nil
        exibindo("volta_ao_app")
        ad.present(from: tela)
    }

    // MARK: 24 h sem anúncios (intersticial premiado, só a pedido)

    private func carregarPremiado() async {
        guard prontos, !unidadePremiado.isEmpty, premiado == nil else { return }
        do {
            let ad = try await RewardedInterstitialAd.load(with: unidadePremiado, request: Request())
            ad.fullScreenContentDelegate = self
            premiado = ad
            premiadoDisponivel = true
        } catch { print("CurriculoAds: premiado: \(error.localizedDescription)") }
    }

    /// `aoTerminar(true)` se a pessoa ganhou as 24 h.
    func assistirParaFicarSemAnuncios(aoTerminar: @escaping (Bool) -> Void) {
        guard let ad = premiado, let tela = Self.telaNoTopo() else {
            registrar("oportunidade", formato: "rewarded_interstitial", posicao: "sem_anuncios_24h", ["resultado": "sem_anuncio"])
            Task { await carregarPremiado() }
            aoTerminar(false)
            return
        }
        mostrarPremiado(ad, tela: tela, posicao: "sem_anuncios_24h", aoTerminar: aoTerminar) { [weak self] in
            guard let self else { return }
            let ate = Date().addingTimeInterval(RegrasTelaCheia.livre)
            self.defaults.set(ate, forKey: "anuncios.livreAte")
            self.livreAte = ate
        }
    }

    // MARK: Premiado antes de compartilhar o PDF (a recompensa é o próprio envio)

    private static let posicaoEnvio = "compartilhar_pdf"

    /// true: a tela mostra a introdução (com opção de pular) e chama `mostrarAntesDeCompartilhar`.
    /// false: segue com o intersticial na volta do compartilhamento.
    func premiadoAntesDeCompartilhar() -> Bool {
        guard habilitado, !unidadePremiado.isEmpty else { return false }
        let motivo = RegrasTelaCheia.bloqueio(pronto: prontos && !telaCheia, pessoaNova: pessoaNova, livre: livre, desdeUltima: desdeUltima(), exibidosNaSessao: exibidosNaSessao)
            ?? (premiado == nil ? "sem_anuncio" : nil)
        if let motivo { registrar("oportunidade", formato: "rewarded_interstitial", posicao: Self.posicaoEnvio, ["resultado": motivo]) }
        return motivo == nil
    }

    /// Cancelou na introdução: sem vídeo, sem envio (a recompensa é o compartilhamento).
    func cancelouPremiado() {
        registrar("oportunidade", formato: "rewarded_interstitial", posicao: Self.posicaoEnvio, ["resultado": "cancelado"])
    }

    /// A recompensa é o compartilhamento: `aoTerminar(true)` se ganhou a recompensa ou se não houve anúncio para
    /// mostrar (falta de anúncio nunca trava o envio). Fechou o vídeo antes: false, e o PDF não sai.
    func mostrarAntesDeCompartilhar(aoTerminar: @escaping (Bool) -> Void) {
        guard let ad = premiado, let tela = Self.telaNoTopo() else {
            registrar("oportunidade", formato: "rewarded_interstitial", posicao: Self.posicaoEnvio, ["resultado": "sem_anuncio"])
            aoTerminar(true)
            return
        }
        registrar("oportunidade", formato: "rewarded_interstitial", posicao: Self.posicaoEnvio, ["resultado": "exibido"])
        ultimaExibicao = Date()
        exibidosNaSessao += 1
        mostrarPremiado(ad, tela: tela, posicao: Self.posicaoEnvio, aoTerminar: aoTerminar, liberaSeFalhar: true) {}
    }

    private func mostrarPremiado(_ ad: RewardedInterstitialAd, tela: UIViewController, posicao: String, aoTerminar: @escaping (Bool) -> Void, liberaSeFalhar: Bool = false, aoGanhar: @escaping () -> Void) {
        premiado = nil
        premiadoDisponivel = false
        ganhouPremio = false
        aoTerminarPremiado = aoTerminar
        premiadoLiberaSeFalhar = liberaSeFalhar
        telaCheia = true
        posicaoAtual = posicao
        ad.present(from: tela) { [weak self] in
            guard let self else { return }
            aoGanhar()
            self.ganhouPremio = true
            self.registrar("recompensa", formato: "rewarded_interstitial", posicao: posicao)
        }
    }

    // MARK: Tela cheia (callbacks)

    private func formato(_ ad: FullScreenPresentingAd) -> String {
        if ad is AppOpenAd { return "app_open" }
        if ad is RewardedInterstitialAd { return "rewarded_interstitial" }
        return "interstitial"
    }

    func ad(_ ad: FullScreenPresentingAd, didRecordPaidEventWith value: AdValue) {
        registrarPagamento(formato: formato(ad), posicao: posicaoAtual, valor: value)
    }

    func adDidRecordImpression(_ ad: FullScreenPresentingAd) { registrar("impressao", formato: formato(ad), posicao: posicaoAtual) }

    func adDidRecordClick(_ ad: FullScreenPresentingAd) {
        ignorarProximaVolta = true
        registrar("clique", formato: formato(ad), posicao: posicaoAtual)
    }

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        telaCheia = false
        terminouPremiado(ad, ganhouPremio)
        Task {
            await carregarIntersticial()
            await carregarAppOpen()
            await carregarPremiado()
        }
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        telaCheia = false
        terminouPremiado(ad, premiadoLiberaSeFalhar)
        print("CurriculoAds: \(formato(ad)): \(error.localizedDescription)")
    }

    private func terminouPremiado(_ ad: FullScreenPresentingAd, _ ok: Bool) {
        guard ad is RewardedInterstitialAd, let f = aoTerminarPremiado else { return }
        aoTerminarPremiado = nil
        f(ok)
    }

    // MARK: Nativo na lista de currículos

    /// Lista aberta: troca o nativo se já teve impressão há 60 s ou foi carregado há mais de 1 h.
    func entrarNaLista() {
        if livreAte != nil && !livre { livreAte = nil }
        let gasto = (nativoImpressoEm.map { Date().timeIntervalSince($0) >= 60 } ?? false) || (nativoCarregadoEm.map { Date().timeIntervalSince($0) > 3600 } ?? false)
        if nativo == nil || gasto { carregarNativo() }
    }

    private func carregarNativo() {
        guard usaNativo, prontos, carregador == nil else { return }
        let midia = NativeAdMediaAdLoaderOptions()
        midia.mediaAspectRatio = .landscape
        let video = VideoOptions()
        video.shouldStartMuted = true
        let c = AdLoader(adUnitID: unidadeNativa, rootViewController: Self.telaNoTopo(), adTypes: [.native], options: [midia, video])
        c.delegate = self
        carregador = c
        c.load(Request())
    }

    func adLoader(_ adLoader: AdLoader, didReceive nativeAd: NativeAd) {
        nativeAd.delegate = self
        nativo = nativeAd
        nativoCarregadoEm = Date()
        nativoImpressoEm = nil
        carregador = nil
    }

    func adLoader(_ adLoader: AdLoader, didFailToReceiveAdWithError error: Error) {
        print("CurriculoAds: nativo: \(error.localizedDescription)")
        carregador = nil
    }

    func nativeAdDidRecordImpression(_ nativeAd: NativeAd) {
        nativoImpressoEm = Date()
        registrar("impressao", formato: "native", posicao: "lista")
    }

    func nativeAdDidRecordClick(_ nativeAd: NativeAd) {
        ignorarProximaVolta = true
        registrar("clique", formato: "native", posicao: "lista")
    }

    func nativeAd(_ nativeAd: NativeAd, didRecordPaidEventWith value: AdValue) {
        registrarPagamento(formato: "native", posicao: "lista", valor: value)
    }

    static func telaNoTopo() -> UIViewController? {
        let cenas = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let cena = cenas.first { $0.activationState == .foregroundActive } ?? cenas.first
        var vc = cena?.windows.first(where: \.isKeyWindow)?.rootViewController ?? cena?.windows.first?.rootViewController
        while let apresentado = vc?.presentedViewController { vc = apresentado }
        return vc
    }
}
