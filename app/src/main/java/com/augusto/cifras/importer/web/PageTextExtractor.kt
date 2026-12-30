package com.augusto.cifras.importer.web

import com.augusto.cifras.importer.text.ChordSheetTextParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/**
 * Lê o texto da página que o usuário abriu no navegador do app, quando ele pede.
 * Equivale a selecionar e copiar a cifra: usa só o que já está na tela.
 */
object PageTextExtractor {

    /**
     * Executado na página aberta. Devolve título, artista, tom, os blocos `<pre>` e o texto visível.
     *
     * Os blocos são lidos pelo texto dos nós, não pelo texto renderizado: assim o estilo do site
     * (que pode exibir cada acorde como bloco) não quebra a linha. Elementos que não fazem parte
     * da cifra, como anúncios, botões e quadros inseridos no meio dela, são ignorados.
     */
    val SCRIPT = script()

    /**
     * Script com os seletores de um site: [title], [artist] e [key] são lidos como texto e
     * [pre] indica os blocos da cifra. Sem seletor ("") o campo fica vazio.
     */
    fun script(title: String = "h1", artist: String = "h2", key: String = "#cifra_tom", pre: String = "pre"): String = """
        (function() {
          function txt(sel) { var e = sel ? document.querySelector(sel) : null; return e ? e.innerText : ''; }
          var SKIP = /^(SCRIPT|STYLE|IFRAME|INS|BUTTON|ASIDE|NAV|FOOTER|HEADER|FORM|IMG|SVG|VIDEO|NOSCRIPT|FIGURE|DIV|SECTION|UL|OL|LI|TABLE|DIALOG|TEMPLATE)$/;
          var AD = /(^|[\s_-])(ad|ads|adv|anuncio|banner|publicidade|sponsor)([\s_-]|$)/i;
          function clean(node) {
            var out = '';
            for (var i = 0; i < node.childNodes.length; i++) {
              var n = node.childNodes[i];
              if (n.nodeType === 3) { out += n.nodeValue; continue; }
              if (n.nodeType !== 1) continue;
              var tag = n.tagName.toUpperCase();
              if (tag === 'BR') { out += '\n'; continue; }
              var cls = (typeof n.className === 'string' ? n.className : '') + ' ' + (n.id || '');
              if (SKIP.test(tag) || AD.test(cls)) continue;
              out += clean(n);
            }
            return out;
          }
          // Vídeo do YouTube que a página mostra junto com a cifra (para o botão "Ouvir").
          function findVideo() {
            var re = /(?:youtube(?:-nocookie)?\.com\/(?:embed\/|watch\?v=|v\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/;
            var found = '';
            document.querySelectorAll('iframe, a[href], [data-src], [data-video-id], [data-youtube-id]').forEach(function(e) {
              if (found) return;
              var attrs = [e.getAttribute('src'), e.getAttribute('href'), e.getAttribute('data-src')];
              for (var i = 0; i < attrs.length; i++) {
                var m = attrs[i] ? re.exec(attrs[i]) : null;
                if (m) { found = m[1]; return; }
              }
              var id = e.getAttribute('data-video-id') || e.getAttribute('data-youtube-id');
              if (id && /^[A-Za-z0-9_-]{11}(?![A-Za-z0-9_-])/.test(id)) found = id;
            });
            if (!found) {
              var m2 = re.exec(document.documentElement.innerHTML);
              if (m2) found = m2[1];
            }
            return found;
          }
          var pres = [], rawPres = [];
          document.querySelectorAll('$pre').forEach(function(p) { pres.push(clean(p)); rawPres.push(p.innerText); });
          return JSON.stringify({
            url: location.href,
            title: txt('$title'),
            artist: txt('$artist'),
            key: txt('$key'),
            pres: pres,
            rawPres: rawPres,
            pre: pres.join('\n'),
            video: findVideo(),
            body: document.body ? document.body.innerText : ''
          });
        })()
    """

    private val json = Json { ignoreUnknownKeys = true }
    private val KEY = Regex("(?i)\\btom\\s*:?\\s*([A-G][#b♯♭]?m?)(?![\\w#♯♭])")

    /** Propaganda do site no lugar do artista ("Mais praticidade no app do Cifra Club"); o artista vem então do link. */
    private val PROMO = Regex("(?i)\\bapp\\b.*\\bcifra club\\b")

    /** Converte o resultado do script em texto para o importador, ou nulo se não houver cifra. */
    fun toImportText(rawResult: String?): String? {
        if (rawResult.isNullOrBlank() || rawResult == "null") return null
        val page = runCatching {
            val inner = json.decodeFromString<String>(rawResult)
            json.parseToJsonElement(inner) as JsonObject
        }.getOrNull() ?: return null
        fun field(name: String) = (page[name] as? JsonPrimitive)?.content.orEmpty().trim()
        // Vários <pre>: fica só com os que têm acordes, na ordem da página.
        fun blocks(name: String) = (page[name] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?.filter { hasChords(it) }
            .orEmpty()
        // A leitura limpa é a preferida; a renderizada fica de reserva.
        val pres = blocks("pres").ifEmpty { blocks("rawPres") }
        val pre = if (pres.isNullOrEmpty()) field("pre") else pres.joinToString("\n\n") { it.trimEnd() }
        return build(
            title = field("title"),
            artist = field("artist").takeUnless { PROMO.containsMatchIn(it) }.orEmpty(),
            keyText = field("key"),
            pre = pre.trim('\n'),
            body = field("body"),
            video = field("video"),
        )
    }

    private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")

    fun build(title: String, artist: String, keyText: String, pre: String, body: String, video: String = ""): String? {
        val listen = video.takeIf { VIDEO_ID.matches(it) }?.let { "https://www.youtube.com/watch?v=$it" }
        val key = KEY.find(keyText)?.groupValues?.get(1)
            ?: body.lineSequence().firstNotNullOfOrNull { line ->
                KEY.matchEntire(line.trim())?.groupValues?.get(1)
            }
        if (hasChords(pre)) {
            return buildString {
                if (title.isNotBlank()) appendLine(title.lines().first().trim())
                if (artist.isNotBlank()) appendLine(artist.lines().first().trim())
                if (key != null) appendLine("Tom: $key")
                if (listen != null) appendLine("Ouvir: $listen")
                appendLine()
                append(pre)
            }
        }
        // Sem um bloco de cifra conhecido: usa o texto visível; o importador ignora menus.
        return if (hasChords(body)) (listen?.let { "Ouvir: $it\n" } ?: "") + body else null
    }

    private fun hasChords(text: String): Boolean =
        text.lineSequence().any { ChordSheetTextParser.isChordLine(it) }
}
