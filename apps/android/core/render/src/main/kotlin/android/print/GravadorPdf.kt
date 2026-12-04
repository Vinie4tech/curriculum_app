package android.print

import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Grava o PDF do PrintDocumentAdapter da WebView direto num arquivo, sem a tela de impressão do sistema.
 * Fica no pacote android.print porque os construtores dos callbacks não são públicos no SDK.
 * O PDF sai com texto real (o Chromium imprime vetorial), requisito para o ATS ler.
 * Se o sistema recusar (mudança de API), [MotorCurriculo] cai para a tela de impressão do sistema.
 */
object GravadorPdf {
    fun gravar(adapter: PrintDocumentAdapter, atributos: PrintAttributes, arquivo: File, fim: (Boolean) -> Unit) {
        adapter.onStart()
        adapter.onLayout(null, atributos, null, object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                val pfd = ParcelFileDescriptor.open(arquivo, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_READ_WRITE)
                adapter.onWrite(arrayOf(PageRange.ALL_PAGES), pfd, CancellationSignal(), object : PrintDocumentAdapter.WriteResultCallback() {
                    override fun onWriteFinished(pages: Array<out PageRange>?) { pfd.close(); adapter.onFinish(); fim(arquivo.length() > 0) }
                    override fun onWriteFailed(error: CharSequence?) { pfd.close(); adapter.onFinish(); fim(false) }
                    override fun onWriteCancelled() { pfd.close(); adapter.onFinish(); fim(false) }
                })
            }
            override fun onLayoutFailed(error: CharSequence?) { adapter.onFinish(); fim(false) }
            override fun onLayoutCancelled() { adapter.onFinish(); fim(false) }
        }, null)
    }
}
