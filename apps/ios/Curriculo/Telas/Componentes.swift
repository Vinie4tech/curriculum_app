import SwiftUI
import UIKit

/// Etiquetas que quebram linha (como o FlowRow do Compose). Respeita a direção do texto (árabe).
struct Fluxo: Layout {
    var espaco: CGFloat = 6

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let largura = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, linha: CGFloat = 0, maior: CGFloat = 0
        for s in subviews {
            let t = s.sizeThatFits(.unspecified)
            if x > 0, x + t.width > largura { y += linha + espaco; x = 0; linha = 0 }
            x += t.width + espaco
            maior = max(maior, x - espaco)
            linha = max(linha, t.height)
        }
        return CGSize(width: proposal.width ?? maior, height: y + linha)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, linha: CGFloat = 0
        for s in subviews {
            let t = s.sizeThatFits(.unspecified)
            if x > bounds.minX, x + t.width > bounds.maxX { y += linha + espaco; x = bounds.minX; linha = 0 }
            s.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(t))
            x += t.width + espaco
            linha = max(linha, t.height)
        }
    }
}

/// Etiqueta tocável (sugestão, filtro ou item removível).
struct Etiqueta: View {
    let texto: String
    var selecionada = false
    var negrito = false
    var acao: () -> Void

    var body: some View {
        Button(action: acao) {
            Text(texto)
                .font(.subheadline.weight(negrito ? .semibold : .regular))
                .lineLimit(2)
                .padding(.horizontal, 12).padding(.vertical, 7)
                .background(selecionada ? Color.accentColor.opacity(0.18) : Color(uiColor: .secondarySystemFill), in: Capsule())
                .overlay(Capsule().stroke(selecionada ? Color.accentColor : .clear, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

/// Folha de compartilhamento do sistema; `aoTerminar` é chamado quando ela fecha.
struct Compartilhar: UIViewControllerRepresentable {
    let itens: [Any]
    let aoTerminar: () -> Void

    func makeUIViewController(context: Context) -> UIActivityViewController {
        let vc = UIActivityViewController(activityItems: itens, applicationActivities: nil)
        vc.completionWithItemsHandler = { _, _, _, _ in aoTerminar() }
        return vc
    }

    func updateUIViewController(_ vc: UIActivityViewController, context: Context) {}
}

/// Aviso abaixo de um campo (perfil do país).
struct Aviso: View {
    let texto: String
    var forte = false
    var body: some View {
        Label(texto, systemImage: forte ? "exclamationmark.triangle" : "info.circle")
            .font(.footnote)
            .foregroundStyle(forte ? Color.orange : Color.secondary)
    }
}

struct SeloNota: View {
    let nota: Int
    var body: some View {
        Text("\(nota)").font(.title3.bold()).foregroundStyle(corNota(nota))
            .frame(width: 48, height: 48)
            .background(corNota(nota).opacity(0.14), in: Circle())
    }
}
