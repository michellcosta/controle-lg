package com.michelloliveira.controlelg

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.michelloliveira.controlelg.data.TvRepository
import com.michelloliveira.controlelg.tv.DiscoveredTv
import com.michelloliveira.controlelg.tv.PonteServer
import com.michelloliveira.controlelg.tv.SemWifiException
import com.michelloliveira.controlelg.tv.Lounge
import com.michelloliveira.controlelg.tv.Ssdp
import com.michelloliveira.controlelg.tv.TvApp
import com.michelloliveira.controlelg.tv.TvChannel
import com.michelloliveira.controlelg.tv.TvClient
import com.michelloliveira.controlelg.tv.TvConnectionState
import com.michelloliveira.controlelg.tv.TvNetwork
import com.michelloliveira.controlelg.tv.Wol
import com.michelloliveira.controlelg.update.Updates
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = TvRepository(app)
    val tv = TvClient(app, repo)

    val keyboardSheet = MutableStateFlow(false)
    val numberSheet = MutableStateFlow(false)
    val showApps = MutableStateFlow(false)
    val showSettings = MutableStateFlow(false)
    val showYouTube = MutableStateFlow(false)

    /** modo do controle: true = mágico (touchpad grande), false = clássico (D-pad) */
    val magicMode = MutableStateFlow(repo.magicMode)

    fun setMagicMode(enabled: Boolean) {
        magicMode.value = enabled
        repo.magicMode = enabled
    }

    /** dicas do touchpad: legenda some depois do primeiro arrasto real */
    val touchpadHintsDone = MutableStateFlow(repo.touchpadHintsDone)

    fun markTouchpadHintsLearned() {
        if (!touchpadHintsDone.value) {
            touchpadHintsDone.value = true
            repo.touchpadHintsDone = true
        }
    }

    // --------------------------------------------- apps favoritos da home

    val featuredIds = MutableStateFlow(repo.featuredIds)
    val pillsHintDone = MutableStateFlow(repo.pillsHintDone)
    val showAppPicker = MutableStateFlow(false)
    val pickerSelected = MutableStateFlow<List<String>>(emptyList())

    /** pílulas da home: favoritos salvos ou padrão (prime/netflix/youtube) */
    fun featuredPills(): List<TvApp> {
        val byId = apps.value.associateBy { it.id }
        val chosen = featuredIds.value.mapNotNull(byId::get)
        if (chosen.isNotEmpty()) return chosen
        return defaultPicks(apps.value)
    }

    private fun defaultPicks(apps: List<TvApp>): List<TvApp> {
        if (apps.isEmpty()) return emptyList()
        val find: (String) -> TvApp? = { kw ->
            apps.firstOrNull { it.id.contains(kw, true) || it.title.contains(kw, true) }
        }
        val netflix = find("netflix")
        val prime = find("amazon") ?: find("prime")
        val youtube = find("youtube")
        val r = listOfNotNull(prime, netflix, youtube).distinctBy { it.id }
        return if (r.isNotEmpty()) r else apps.take(3)
    }

    fun openAppPicker() {
        if (apps.value.isEmpty()) loadApps()
        val byId = apps.value.associateBy { it.id }
        val current = featuredIds.value
            .mapNotNull(byId::get)
            .ifEmpty { defaultPicks(apps.value) }
        pickerSelected.value = current.map { it.id }
        showAppPicker.value = true
    }

    fun closeAppPicker() {
        showAppPicker.value = false
    }

    /** marca/desmarca um app no seletor (máximo 3) */
    fun togglePickerApp(id: String) {
        val cur = pickerSelected.value.toMutableList()
        if (cur.contains(id)) {
            cur.remove(id)
        } else if (cur.size < 3) {
            cur.add(id)
        }
        pickerSelected.value = cur
    }

    fun savePickerApps() {
        featuredIds.value = pickerSelected.value
        repo.featuredIds = featuredIds.value
        markPillsHintLearned()
        showAppPicker.value = false
    }

    fun markPillsHintLearned() {
        if (!pillsHintDone.value) {
            pillsHintDone.value = true
            repo.pillsHintDone = true
        }
    }

    // ----------------------------------------------------- Saimo TV (Lounge params)

    private val saimoAppId = "com.nxconnect.tv"
    val showSaimoSheet = MutableStateFlow(false)
    val saimoError = MutableStateFlow<String?>(null)

    fun openSaimoSheet() {
        saimoError.value = null
        vitrineAba.value = 0 // sempre começa na home do card
        vitrineFecharDetalhe()
        showSaimoSheet.value = true
        conectarPonte()
    }

    // ---- Ponte local com o Saimo: o celular é o servidor, o Saimo conecta ----

    private var ponte: PonteServer? = null
    private var ponteToken = ""
    val ponteConectada = MutableStateFlow(false)
    /** último estado enviado pelo Saimo: {tela, tocando:{titulo, pos, dur, ...}} */
    val saimoEstado = MutableStateFlow<JSONObject?>(null)
    private val respostas = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private val proximoReq = AtomicInteger(1)

    private fun garantirPonte(): PonteServer {
        ponte?.let { return it }
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        ponteToken = bytes.joinToString("") { "%02x".format(it) }
        val srv = PonteServer(ponteToken, ::aoTextoPonte, ipEsperado = { repo.tvIp }) { ligada ->
            ponteConectada.value = ligada
            if (!ligada) saimoEstado.value = null
        }
        srv.iniciar()
        ponte = srv
        return srv
    }

    private fun aoTextoPonte(texto: String) {
        val j = try { JSONObject(texto) } catch (_: Exception) { return }
        when (j.optString("t")) {
            "estado" -> saimoEstado.value = j.optJSONObject("e")
            "res" -> respostas.remove(j.optInt("id"))?.complete(j)
        }
    }

    /** Pede ao Saimo para conectar na ponte (launch com o endereço do celular). */
    fun conectarPonte() {
        if (ponteConectada.value) return
        val ip = PonteServer.ipLocal() ?: run {
            saimoError.value = "Sem Wi-Fi: não achei o IP do celular"
            return
        }
        val srv = garantirPonte()
        saimoExec(
            JSONObject().put("acao", "ponte")
                .put("url", "ws://$ip:${srv.porta}")
                .put("token", ponteToken),
            "Ligando ao NX…",
        )
    }

    /**
     * Para testar o app da TV no navegador do notebook: comando de console que liga aquela página à
     * ponte deste celular (porta e token mudam a cada abertura do app). Null sem Wi-Fi.
     */
    fun comandoPonteNavegador(): String? {
        val ip = PonteServer.ipLocal() ?: return null
        val srv = garantirPonte()
        return "SaimoPonte.conectar(\"ws://$ip:${srv.porta}\", \"$ponteToken\")"
    }

    /** Pergunta ao Saimo (busca, guia, jogos…) pela ponte; null se sem ponte ou sem resposta. */
    suspend fun saimoPerguntar(q: String, args: JSONObject = JSONObject()): JSONObject? {
        val srv = ponte ?: return null
        if (!srv.conectado()) return null
        val id = proximoReq.getAndIncrement()
        val espera = CompletableDeferred<JSONObject>()
        respostas[id] = espera
        // Socket não pode ser escrito na thread principal (NetworkOnMainThreadException).
        val ok = withContext(Dispatchers.IO) {
            srv.enviar(
                JSONObject().put("t", "req").put("id", id).put("q", q).put("args", args).toString(),
            )
        }
        if (!ok) {
            respostas.remove(id)
            return null
        }
        val r = withTimeoutOrNull(15_000) { espera.await() }
        respostas.remove(id)
        return r?.takeIf { it.optBoolean("ok") }?.optJSONObject("dados")
            ?: r?.takeIf { it.optBoolean("ok") }?.let { JSONObject().put("lista", it.optJSONArray("dados")) }
    }

    // ---- Vitrine: o celular pergunta, o Saimo responde pela ponte ----------

    val showVitrine = MutableStateFlow(false)
    val vitrineBusca = MutableStateFlow<List<ItemVitrine>>(emptyList())
    /** Texto da busca fica aqui para sobreviver à ida e volta da ficha do título. */
    val vitrineTexto = MutableStateFlow("")
    val vitrineAgora = MutableStateFlow<List<CanalAgora>>(emptyList())
    val vitrineJogos = MutableStateFlow<List<JogoHoje>>(emptyList())
    val vitrineFavoritos = MutableStateFlow<List<String>>(emptyList())
    val vitrineContinuar = MutableStateFlow<ContinuarAssistindo?>(null)
    /** Filmes e séries com ponto guardado na TV (Saimo 2.1.17+), mais recentes primeiro. */
    val vitrineContinuarLista = MutableStateFlow<List<ItemEmAndamento>>(emptyList())
    val vitrineFilas = MutableStateFlow<List<FilaVitrine>>(emptyList())
    /** On Demand por categoria (filmes, series, animes, doramas, novelas, kids): fileiras da TV. */
    val vitrineSecoes = MutableStateFlow<Map<String, List<FilaVitrine>>>(emptyMap())
    /** Capas (até 4) de cada categoria do On Demand, para o mosaico dos cartões da home. */
    val vitrineCapasSecoes = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    /** Categoria que o On Demand deve abrir selecionada (vem dos cartões da home); vazia = Tudo. */
    val vitrineCategoriaOd = MutableStateFlow("")
    val vitrineCanais = MutableStateFlow<List<CanalTv>>(emptyList())
    val vitrineCategorias = MutableStateFlow<List<CategoriaTv>>(emptyList())
    val vitrineFavItens = MutableStateFlow<List<ItemVitrine>>(emptyList())
    /** Tela aberta dentro do card do Saimo: 0 home do card, 1 Buscar, 2 Ao vivo, 3 Jogos, 4 Lista. */
    val vitrineAba = MutableStateFlow(0)
    val vitrineCarregando = MutableStateFlow(false)
    val vitrineMsg = MutableStateFlow<String?>(null)
    private var buscaJob: kotlinx.coroutines.Job? = null

    /** Resultados de vídeo do YouTube na busca universal (separados dos da tela do YouTube). */
    val vitrineYt = MutableStateFlow<List<YtResult>>(emptyList())
    val vitrineYtBuscando = MutableStateFlow(false)
    /** Pedido para a aba Buscar ligar o microfone assim que abrir (botão de voz da home). */
    val vitrineEscutar = MutableStateFlow(false)
    private var ytJob: kotlinx.coroutines.Job? = null

    /** O Saimo está instalado na TV (ou já conectado)? Sem ele a busca só tem YouTube e apps. */
    fun temSaimo(): Boolean =
        apps.value.any { it.id == saimoAppId } || tv.foregroundApp.value == saimoAppId || ponteConectada.value

    fun openVitrine(escutar: Boolean = false) {
        if (temSaimo()) conectarPonte()
        // não existe mais um card de Catálogo: tudo abre dentro do card do Saimo
        saimoError.value = null
        showSaimoSheet.value = true
        vitrineMsg.value = null
        vitrineEscutar.value = escutar
        if (escutar) vitrineAba.value = 1 // falar abre direto na busca
    }

    /** Abre a busca universal já com o texto e roda tudo (Saimo, YouTube e apps). */
    fun abrirBuscaUniversal(texto: String) {
        vitrineTexto.value = texto
        openVitrine()
        vitrineAba.value = 1
        vitrineBuscar(texto, completo = true)
    }

    fun abrirAppTv(app: TvApp) {
        launchTv { tv.launchApp(app.id) }
        closeVitrine()
    }

    fun closeVitrine() {
        showSaimoSheet.value = false
        vitrineFecharDetalhe()
    }

    private suspend fun perguntar(q: String, args: JSONObject = JSONObject()): JSONObject? {
        vitrineCarregando.value = true
        try {
            // A TV leva alguns segundos para abrir o Saimo e conectar: espera em vez de desistir.
            if (ponte?.conectado() != true) {
                conectarPonte()
                var t = 0
                while (ponte?.conectado() != true && t < 24_000) {
                    delay(500)
                    t += 500
                    if (t % 8_000 == 0) conectarPonte() // reenvia o pedido se a TV não pegou
                }
            }
            val r = saimoPerguntar(q, args)
            vitrineMsg.value = if (r == null) "Sem resposta do NX. Abra o NX na TV e tente de novo." else null
            return r
        } finally {
            vitrineCarregando.value = false
        }
    }

    private fun <T> JSONArray?.mapObjs(f: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optJSONObject(it)?.let(f) }
    }

    /** Busca com espera de 400 ms: só pergunta quando a pessoa para de digitar. */
    fun vitrineBuscar(q: String, completo: Boolean = false) {
        buscaJob?.cancel()
        if (q.trim().length < 2) {
            vitrineBusca.value = emptyList()
            vitrineYt.value = emptyList()
            return
        }
        // sem Saimo não há catálogo para perguntar (e a espera pela ponte travaria a busca)
        if (!temSaimo()) {
            vitrineBusca.value = emptyList()
            return
        }
        buscaJob = viewModelScope.launch {
            delay(if (completo) 0 else 400)
            val r = perguntar("busca", JSONObject().put("q", q.trim()))
            vitrineBusca.value = r?.optJSONArray("lista").mapObjs {
                ItemVitrine(
                    titulo = it.optString("titulo"),
                    tipo = it.optString("tipo"),
                    ano = it.optInt("ano"),
                    capa = it.optString("capa"),
                    sinopse = it.optString("sinopse"),
                    categoria = it.optString("categoria"),
                )
            }
        }
    }

    /** Abre o Catálogo numa aba (0 Início, 1 Buscar, 2 Ao vivo, 3 Jogos, 4 Lista) — vem dos atalhos do card. */
    fun abrirCatalogoNaAba(aba: Int) {
        vitrineFecharDetalhe()
        vitrineAba.value = aba
        openVitrine()
    }

    /** Aba Ao vivo: todos os canais por categoria, como na TV. */
    fun vitrineCarregarCanais() {
        viewModelScope.launch {
            val r = perguntar("canais") ?: return@launch
            vitrineCategorias.value = r.optJSONArray("categorias").mapObjs { CategoriaTv(it.optString("nome"), it.optInt("n")) }
            vitrineCanais.value = r.optJSONArray("lista").mapObjs {
                CanalTv(it.optString("nome"), it.optString("logo"), it.optString("categoria"))
            }
        }
    }

    private fun itemVitrineDe(it: JSONObject) = ItemVitrine(
        titulo = it.optString("titulo"),
        tipo = it.optString("tipo"),
        ano = it.optInt("ano"),
        capa = it.optString("capa"),
        sinopse = it.optString("sinopse"),
        categoria = it.optString("categoria"),
        secao = it.optString("secao"),
    )

    /** Aba Início: o que está em alta, lançamentos e gêneros — as mesmas fileiras da TV. */
    fun vitrineCarregarDescobrir() {
        viewModelScope.launch {
            val r = perguntar("descobrir") ?: return@launch
            vitrineFilas.value = r.optJSONArray("filas").mapObjs { f ->
                FilaVitrine(f.optString("titulo"), f.optJSONArray("itens").mapObjs { itemVitrineDe(it) })
            }
            vitrineContinuar.value = r.optJSONObject("continuar")?.let {
                ContinuarAssistindo(it.optString("titulo"), it.optInt("pos"), it.optInt("dur"), it.optString("capa"))
            }
        }
    }

    fun vitrineCarregarCapasSecoes() {
        if (vitrineCapasSecoes.value.isNotEmpty()) return
        viewModelScope.launch {
            val r = perguntar("capasSecoes") ?: return@launch
            val mapa = mutableMapOf<String, List<String>>()
            for (k in listOf("filmes", "series", "animes", "doramas", "novelas", "kids")) {
                val a = r.optJSONArray(k) ?: continue
                mapa[k] = (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
            }
            if (mapa.isNotEmpty()) vitrineCapasSecoes.value = mapa
        }
    }

    /** Abre o On Demand já na categoria escolhida na home. */
    fun abrirOnDemand(kind: String) {
        vitrineCategoriaOd.value = kind
        abrirCatalogoNaAba(5)
    }

    fun vitrineCarregarSecao(kind: String) {
        viewModelScope.launch {
            val r = perguntar("secao", JSONObject().put("kind", kind)) ?: return@launch
            val filas = r.optJSONArray("filas").mapObjs { f ->
                FilaVitrine(f.optString("titulo"), f.optJSONArray("itens").mapObjs { itemVitrineDe(it) })
            }
            vitrineSecoes.value = vitrineSecoes.value + (kind to filas)
        }
    }

    private fun chaveFala(t: String) = t.lowercase().filter { it.isLetterOrDigit() }

    /** Nome do canal da TV que combina com o que a pessoa falou ("globo rj" -> "Globo RJ"); null se não achar. */
    private fun canalPorFala(texto: String): String? {
        val k = chaveFala(texto)
        if (k.length < 3) return null
        val todos = vitrineCanais.value.map { it.nome } +
            vitrineFavItens.value.filter { it.tipo == "channel" }.map { it.titulo }
        return todos.firstOrNull { chaveFala(it) == k }
            ?: todos.firstOrNull { chaveFala(it).startsWith(k) }
            ?: todos.firstOrNull { chaveFala(it).contains(k) }
    }

    /** Favorita ou tira dos favoritos um canal ao vivo (a lista é da TV) e já reflete aqui. */
    fun vitrineMarcarFavoritoCanal(c: CanalTv, ligar: Boolean) {
        saimoOrdem("marcarFavorito", if (ligar) "Canal nos favoritos" else "Canal fora dos favoritos") {
            put("titulo", c.nome)
            put("ligar", ligar)
        }
        vitrineFavoritos.value = if (ligar) (vitrineFavoritos.value + c.nome).distinct() else vitrineFavoritos.value - c.nome
        vitrineFavItens.value = if (ligar) {
            if (vitrineFavItens.value.any { it.titulo == c.nome }) vitrineFavItens.value
            else vitrineFavItens.value + ItemVitrine(c.nome, "channel", 0, c.logo, "", c.categoria)
        } else vitrineFavItens.value.filter { it.titulo != c.nome }
    }

    /** Marca ou desmarca o favorito na TV (a lista de favoritos é dela) e já reflete aqui. */
    fun vitrineMarcarFavorito(d: DetalheTv, ligar: Boolean) {
        saimoOrdem("marcarFavorito", if (ligar) "Adicionado à lista" else "Removido da lista") {
            put("titulo", d.titulo)
            put("ligar", ligar)
        }
        vitrineDetalhe.value = vitrineDetalhe.value?.takeIf { it.titulo == d.titulo }?.copy(favorito = ligar) ?: vitrineDetalhe.value
        vitrineFavoritos.value = if (ligar) (vitrineFavoritos.value + d.titulo).distinct() else vitrineFavoritos.value - d.titulo
        vitrineFavItens.value = if (ligar) {
            if (vitrineFavItens.value.any { it.titulo == d.titulo }) vitrineFavItens.value
            else vitrineFavItens.value + ItemVitrine(d.titulo, d.tipo, d.ano, d.capa, d.sinopse.take(280), "")
        } else vitrineFavItens.value.filter { it.titulo != d.titulo }
    }

    fun vitrineCarregarAgora() {
        viewModelScope.launch {
            val r = perguntar("agora", JSONObject().put("limite", 24)) ?: return@launch
            vitrineAgora.value = r.optJSONArray("lista").mapObjs {
                CanalAgora(
                    canal = it.optString("canal"),
                    logo = it.optString("logo"),
                    agora = it.optString("agora"),
                    proximo = it.optString("proximo"),
                    progresso = it.optDouble("progresso", 0.0).toFloat().coerceIn(0f, 1f),
                )
            }
        }
    }

    // ---- EPG da aba Ao vivo (Saimo 2.1.20+): agora/a seguir, guia do canal e busca de programa ----

    val vitrineEpg = MutableStateFlow<Map<String, EpgCanal>>(emptyMap())
    val vitrineGuia = MutableStateFlow<Map<String, List<ProgramaTv>>>(emptyMap())
    val vitrineProgramas = MutableStateFlow<List<ProgramaCanal>>(emptyList())
    private var epgJob: kotlinx.coroutines.Job? = null
    private var programaJob: kotlinx.coroutines.Job? = null

    private fun programaDe(o: JSONObject?) = o?.let {
        ProgramaTv(it.optString("t"), it.optLong("ini"), it.optLong("fim"), it.optString("d"))
    }

    /** Pede à TV o que passa agora nos canais visíveis; só os que não têm EPG ou cujo programa já acabou. */
    fun vitrineCarregarEpg(nomes: List<String>) {
        val agora = System.currentTimeMillis()
        val atual = vitrineEpg.value
        val faltam = nomes.distinct().filter { n ->
            val e = atual[n]
            e == null || (if (e.agora == null && e.seguinte == null) e.validoAte else (e.agora?.fim ?: e.seguinte!!.ini)) <= agora
        }.take(30)
        if (faltam.isEmpty()) return
        epgJob?.cancel()
        epgJob = viewModelScope.launch {
            val r = perguntar("epg", JSONObject().put("nomes", JSONArray(faltam))) ?: return@launch
            val novo = atual.toMutableMap().also { it.putAll(vitrineEpg.value) }
            // quem a TV não conhece fica marcado vazio, para não repetir o pedido a cada rolagem
            faltam.forEach { n -> if (novo[n] == null) novo[n] = EpgCanal(null, null, System.currentTimeMillis() + 10 * 60_000L) }
            r.optJSONArray("lista").mapObjs { o ->
                novo[o.optString("canal")] = EpgCanal(programaDe(o.optJSONObject("agora")), programaDe(o.optJSONObject("seguinte")), 0L)
            }
            vitrineEpg.value = novo
        }
    }

    fun vitrineCarregarGuia(nome: String) {
        if (vitrineGuia.value.containsKey(nome)) return
        viewModelScope.launch {
            val r = perguntar("guia", JSONObject().put("nome", nome)) ?: return@launch
            vitrineGuia.value = vitrineGuia.value + (nome to r.optJSONArray("lista").mapObjs { programaDe(it)!! })
        }
    }

    fun vitrineBuscarPrograma(q: String) {
        programaJob?.cancel()
        if (q.trim().length < 3) {
            vitrineProgramas.value = emptyList()
            return
        }
        programaJob = viewModelScope.launch {
            delay(450)
            val r = perguntar("programa", JSONObject().put("q", q.trim())) ?: return@launch
            vitrineProgramas.value = r.optJSONArray("lista").mapObjs {
                ProgramaCanal(it.optString("canal"), it.optString("logo"), it.optString("categoria"), it.optString("t"), it.optLong("ini"), it.optLong("fim"))
            }
        }
    }

    fun vitrineCarregarJogos() {
        viewModelScope.launch {
            val r = perguntar("jogos") ?: return@launch
            vitrineJogos.value = r.optJSONArray("lista").mapObjs {
                JogoHoje(
                    casa = it.optString("casa"),
                    fora = it.optString("fora"),
                    liga = it.optString("liga"),
                    estado = it.optString("estado"),
                    resumo = it.optString("resumo"),
                    placar = if (it.isNull("placarCasa") || it.isNull("placarFora")) it.optString("placar")
                    else "${it.optInt("placarCasa")} x ${it.optInt("placarFora")}",
                    canal = it.optString("canal"),
                    inicio = it.optLong("inicio"),
                    casaLogo = it.optString("casaLogo"),
                    foraLogo = it.optString("foraLogo"),
                    ligaLogo = it.optString("ligaLogo"),
                    canalLogo = it.optString("canalLogo"),
                    fim = it.optLong("fim"),
                )
            }
        }
    }

    fun vitrineCarregarLista() {
        viewModelScope.launch {
            val r = perguntar("minhaLista") ?: return@launch
            vitrineFavoritos.value = r.optJSONArray("favoritos")?.let { a ->
                (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
            } ?: emptyList()
            val daTv = r.optJSONArray("itens").mapObjs { itemVitrineDe(it) }
            // a TV só devolveu o nome (canal que não achou na hora): se é um canal ao vivo conhecido, volta a ser canal
            val canaisConhecidos = vitrineCanais.value.associateBy { chaveFala(it.nome) }
            val ajustados = daTv.map { f ->
                val c = canaisConhecidos[chaveFala(f.titulo)]
                if (f.tipo != "channel" && f.capa.isBlank() && c != null) ItemVitrine(c.nome, "channel", 0, c.logo, "", c.categoria) else f
            }
            // canal favoritado agora há pouco que a TV ainda não refletiu não some da lista
            val locais = vitrineFavItens.value.filter { l -> l.tipo == "channel" && ajustados.none { it.titulo == l.titulo } && l.titulo in vitrineFavoritos.value }
            vitrineFavItens.value = ajustados + locais
            vitrineContinuarLista.value = r.optJSONArray("continuarLista").mapObjs {
                ItemEmAndamento(
                    item = itemVitrineDe(it),
                    pos = it.optInt("pos"),
                    dur = it.optInt("dur"),
                    temporada = it.optInt("temporada"),
                    episodio = it.optInt("episodio"),
                )
            }
            vitrineContinuar.value = r.optJSONObject("continuar")?.let {
                ContinuarAssistindo(
                    titulo = it.optString("titulo"),
                    pos = it.optInt("pos"),
                    dur = it.optInt("dur"),
                    capa = it.optString("capa"),
                )
            }
        }
    }

    // ---- Detalhe do título no celular (Saimo 2.1.9+): sinopse, temporadas e episódios ----

    val vitrineDetalhe = MutableStateFlow<DetalheTv?>(null)
    val vitrineDetalheCarregando = MutableStateFlow(false)
    private var detalheJob: kotlinx.coroutines.Job? = null

    /** Abre a ficha do filme/série aqui no celular; os episódios chegam da TV logo depois. */
    fun vitrineAbrirDetalhe(item: ItemVitrine) {
        detalheJob?.cancel()
        // já mostra o que a busca trouxe; a TV completa (sinopse inteira, episódios)
        vitrineDetalhe.value = DetalheTv(
            titulo = item.titulo,
            tipo = item.tipo,
            ano = item.ano,
            capa = item.capa,
            sinopse = item.sinopse,
        )
        vitrineDetalheCarregando.value = true
        detalheJob = viewModelScope.launch {
            try {
                val r = perguntar(
                    "detalhe",
                    JSONObject().put("titulo", item.titulo).put("tipo", item.tipo).put("capa", item.capa),
                ) ?: return@launch
                if (vitrineDetalhe.value?.titulo != item.titulo) return@launch
                vitrineDetalhe.value = DetalheTv(
                    titulo = r.optString("titulo").ifBlank { item.titulo },
                    tipo = r.optString("tipo").ifBlank { item.tipo },
                    ano = r.optInt("ano").takeIf { it > 0 } ?: item.ano,
                    capa = r.optString("capa").ifBlank { item.capa },
                    sinopse = r.optString("sinopse").ifBlank { item.sinopse },
                    generos = r.optString("generos"),
                    nota = r.optDouble("nota", 0.0),
                    classificacao = r.optString("classificacao"),
                    favorito = r.optBoolean("favorito"),
                    audios = r.optJSONArray("audios")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                    fontes = r.optInt("fontes"),
                    episodios = r.optJSONArray("episodios").mapObjs {
                        EpisodioTv(
                            i = it.optInt("i"),
                            temporada = it.optInt("temporada"),
                            numero = it.optInt("numero"),
                            titulo = it.optString("titulo"),
                        )
                    },
                    carregado = true,
                )
            } finally {
                vitrineDetalheCarregando.value = false
            }
        }
    }

    fun vitrineFecharDetalhe() {
        detalheJob?.cancel()
        vitrineDetalhe.value = null
        vitrineDetalheCarregando.value = false
    }

    /** Põe para tocar na TV: filme, ou o episódio escolhido (indice = posição na lista da TV). */
    fun saimoAssistir(d: DetalheTv, indice: Int? = null, audio: String? = null) {
        saimoOrdem("assistir", "\"${d.titulo}\" na TV") {
            put("titulo", d.titulo)
            put("tipo", d.tipo)
            if (indice != null) put("indice", indice)
            if (audio != null) put("audio", audio)
        }
        // os controles de episódio/áudio/legenda ficam na home do card do Saimo
        vitrineFecharDetalhe()
        vitrineAba.value = 0
        showSaimoSheet.value = true
    }

    override fun onCleared() {
        ponte?.let {
            it.enviar("""{"t":"bye"}""")
            it.parar()
        }
        super.onCleared()
    }

    fun closeSaimoSheet() {
        showSaimoSheet.value = false
        vitrineFecharDetalhe()
    }

    /** Executa uma ordem no Saimo; avisa na home E no sheet se o app não estiver instalado */
    private fun saimoExec(params: JSONObject, okMsg: String? = null) = launchTv {
        // "id" único: o Saimo ignora a mesma ordem chegando duas vezes
        // (webOSRelaunch + relaunch) — essencial para pausar/próximo canal.
        params.put("id", System.currentTimeMillis())
        // Com a ponte de pé o Saimo está aberto: manda direto, sem relançar.
        // O socket só pode ser escrito fora da thread principal: antes a escrita falhava em
        // silêncio e toda ordem caía no relançamento do Saimo pela TV (lento, e o vídeo não voltava).
        val enviou = params.optString("acao") != "ponte" && withContext(Dispatchers.IO) {
            ponte?.enviar(JSONObject().put("t", "ordem").put("ordem", params).toString()) == true
        }
        if (enviou) {
            saimoError.value = null
            voiceStatus.value = okMsg ?: "Comando enviado ao NX"
            return@launchTv
        }
        val r = tv.launchSaimo(params)
        val falhou = r == null ||
            r.has("errorText") ||
            (r.has("returnValue") && !r.optBoolean("returnValue"))
        if (falhou) {
            saimoError.value = "NX Connect não instalado nesta TV"
            voiceStatus.value = "NX Connect não instalado nesta TV"
        } else {
            saimoError.value = null
            voiceStatus.value = okMsg ?: "Comando enviado ao NX"
        }
    }

    fun abrirSaimo() = launchTv { tv.launchApp(saimoAppId) }

    fun saimoAbrirCanal(nome: String) = saimoExec(
        JSONObject().put("acao", "abrirCanal").put("nome", nome),
        "Canal \"$nome\" no NX",
    )

    fun saimoAbrirTitulo(titulo: String, tipo: String) = saimoExec(
        JSONObject().put("acao", "abrirTitulo")
            .put("titulo", titulo)
            .put("tipo", tipo), // "movie" ou "series"
        "\"$titulo\" no NX",
    )

    // ---- Ordens de controle (Saimo 2.1.5+): player e navegação -----------

    private fun saimoOrdem(acao: String, msg: String, extra: JSONObject.() -> Unit = {}) =
        saimoExec(JSONObject().put("acao", acao).apply(extra), msg)

    fun saimoPlayPausa() = saimoOrdem("playPausa", "Play/Pause no NX")
    fun saimoPausar() = saimoOrdem("pausar", "Pausado")
    fun saimoTocar() = saimoOrdem("tocar", "Reproduzindo")
    fun saimoPular(segundos: Int) =
        saimoOrdem("pular", (if (segundos > 0) "+" else "") + "${segundos}s") { put("segundos", segundos) }
    fun saimoIrPara(pct: Int) = saimoOrdem("irPara", "Pulo para $pct%") { put("pct", pct) }
    fun saimoPularAbertura() = saimoOrdem("pularAbertura", "Pulando abertura")
    fun saimoProximoEpisodio() = saimoOrdem("proximoEpisodio", "Próximo episódio")
    fun saimoEpisodioAnterior() = saimoOrdem("episodioAnterior", "Episódio anterior")
    fun saimoCanalProximo() = saimoOrdem("canalProximo", "Próximo canal")
    fun saimoCanalAnterior() = saimoOrdem("canalAnterior", "Canal anterior")
    /** Troca de fonte e avisa em qual ficou ("Fonte 2 de 3"), lendo o estado que a TV devolve. */
    fun saimoProximaFonte() {
        val antes = saimoEstado.value?.optJSONObject("tocando")
        val fonteAntes = antes?.optInt("fonte") ?: 0
        if ((antes?.optInt("fontes") ?: 0) == 1) {
            voiceStatus.value = "Este canal tem só 1 fonte"
            return
        }
        saimoOrdem("proximaFonte", "Trocando de fonte…")
        viewModelScope.launch {
            repeat(30) {
                delay(300)
                val t = saimoEstado.value?.optJSONObject("tocando")
                val f = t?.optInt("fonte") ?: 0
                if (t != null && f != 0 && f != fonteAntes) {
                    voiceStatus.value = "Fonte $f de ${t.optInt("fontes")}"
                    return@launch
                }
            }
        }
    }
    fun saimoFavoritar() = saimoOrdem("favoritar", "Favorito alternado")
    // ---- Rádios (NX Connect 2.4.0+): lista e controle pelo celular -----------

    val vitrineRadios = MutableStateFlow<List<RadioTv>>(emptyList())
    val vitrineRadioAbas = MutableStateFlow<List<String>>(emptyList())
    val vitrineRadioAba = MutableStateFlow("")

    /** Pede à TV as rádios de uma aba (vazio = a padrão: Recentes, Favoritas ou Todas) ou a busca por [q]. */
    fun vitrineCarregarRadios(aba: String = "", q: String = "") {
        viewModelScope.launch {
            val r = perguntar("radios", JSONObject().put("aba", aba).put("q", q)) ?: return@launch
            val nomes = r.optJSONArray("abas")
            vitrineRadioAbas.value = if (nomes == null) emptyList() else (0 until nomes.length()).map { nomes.optString(it) }
            vitrineRadioAba.value = r.optString("aba")
            vitrineRadios.value = r.optJSONArray("itens").mapObjs {
                RadioTv(it.optString("nome"), it.optString("logo"), it.optString("estilo"), it.optBoolean("fav"))
            }
        }
    }

    /** Depois de favoritar: pede a lista de novo (um instante, a TV leva um momento para gravar). */
    fun viewModelScopeRecarregarRadios(aba: String, q: String) {
        viewModelScope.launch {
            delay(700)
            vitrineCarregarRadios(aba = aba, q = q)
        }
    }

    fun saimoRadioTocar(nome: String) = saimoOrdem("radioTocar", "Rádio $nome") { put("nome", nome) }
    fun saimoRadioAlternar() = saimoOrdem("radioAlternar", "Play/Pause da rádio")
    fun saimoRadioProxima() = saimoOrdem("radioProx", "Próxima rádio")
    fun saimoRadioAnterior() = saimoOrdem("radioAnt", "Rádio anterior")
    fun saimoRadioParar() = saimoOrdem("radioParar", "Rádio parada")
    fun saimoRadioTimer() = saimoOrdem("radioTimer", "Timer da rádio")
    fun saimoRadioFavoritar(nome: String) = saimoOrdem("radioFavoritar", "Favorito alternado") { put("nome", nome) }

    fun saimoContinuar() {
        saimoOrdem("continuar", "Continuar assistindo")
        voltarParaHomeDoSaimo()
    }

    /** Retoma o título onde parou; os controles do player aparecem na home do card. */
    fun saimoRetomar(e: ItemEmAndamento) {
        saimoOrdem("assistir", "Continuar \"${e.item.titulo}\"") {
            put("titulo", e.item.titulo)
            put("tipo", e.item.tipo)
            put("retomar", true)
            if (e.temporada > 0) { put("temporada", e.temporada); put("episodio", e.episodio) }
        }
        voltarParaHomeDoSaimo()
    }

    private fun voltarParaHomeDoSaimo() {
        vitrineFecharDetalhe()
        vitrineAba.value = 0
        showSaimoSheet.value = true
    }

    // ---- Episódios e faixas (Saimo 2.1.8+): lista e escolha pelo celular -----

    val saimoEpisodios = MutableStateFlow<EpisodiosTv?>(null)
    val saimoFaixas = MutableStateFlow<FaixasTv?>(null)
    val saimoCarregando = MutableStateFlow(false)

    /** Carrega a lista de episódios da série que está tocando. */
    fun saimoCarregarEpisodios() {
        viewModelScope.launch {
            saimoCarregando.value = true
            try {
                val r = saimoPerguntar("episodios") ?: run { saimoEpisodios.value = null; return@launch }
                saimoEpisodios.value = EpisodiosTv(
                    serie = r.optString("serie"),
                    atual = r.optInt("atual", -1),
                    lista = r.optJSONArray("lista").mapObjs {
                        EpisodioTv(
                            i = it.optInt("i"),
                            temporada = it.optInt("temporada"),
                            numero = it.optInt("numero"),
                            titulo = it.optString("titulo"),
                        )
                    },
                )
            } finally {
                saimoCarregando.value = false
            }
        }
    }

    fun saimoEscolherEpisodio(e: EpisodioTv) {
        saimoOrdem("episodio", "T${e.temporada} E${e.numero} no NX") { put("indice", e.i) }
        // a TV troca de episódio: marca já aqui para a lista responder na hora
        saimoEpisodios.value = saimoEpisodios.value?.copy(atual = e.i)
    }

    /** Carrega versões (dublado/legendado, qualidade) e legendas do que está tocando. */
    fun saimoCarregarFaixas() {
        viewModelScope.launch {
            saimoCarregando.value = true
            try {
                val r = saimoPerguntar("faixas") ?: run { saimoFaixas.value = null; return@launch }
                saimoFaixas.value = FaixasTv(
                    fontes = r.optJSONArray("fontes").mapObjs {
                        FonteTv(it.optInt("i"), it.optString("rotulo"), it.optBoolean("ativa"))
                    },
                    legendas = r.optJSONArray("legendas").mapObjs {
                        LegendaTv(it.optString("id"), it.optString("rotulo"), it.optBoolean("ativa"))
                    },
                    legendaLigada = r.optBoolean("legendaLigada"),
                    atraso = r.optDouble("atraso", 0.0),
                    podeLegenda = r.optBoolean("podeLegenda"),
                )
            } finally {
                saimoCarregando.value = false
            }
        }
    }

    fun saimoEscolherFonte(f: FonteTv) {
        saimoOrdem("fonte", "Fonte: ${f.rotulo}") { put("indice", f.i) }
        saimoFaixas.value = saimoFaixas.value?.let { fx ->
            fx.copy(fontes = fx.fontes.map { it.copy(ativa = it.i == f.i) })
        }
    }

    fun saimoEscolherLegenda(l: LegendaTv) {
        saimoOrdem("legenda", "Legenda: ${l.rotulo}") { put("id", l.id) }
        saimoFaixas.value = saimoFaixas.value?.let { fx ->
            fx.copy(legendaLigada = true, legendas = fx.legendas.map { it.copy(ativa = it.id == l.id) })
        }
    }

    fun saimoDesligarLegenda() {
        saimoOrdem("legenda", "Legendas desligadas") { put("desligar", true) }
        saimoFaixas.value = saimoFaixas.value?.let { fx ->
            fx.copy(legendaLigada = false, legendas = fx.legendas.map { it.copy(ativa = false) })
        }
    }

    /** Atraso da legenda em segundos (+/−): a fala chega antes ou depois. */
    fun saimoAtrasoLegenda(delta: Double) {
        saimoOrdem("legenda", "Atraso da legenda") { put("atraso", delta) }
        saimoFaixas.value = saimoFaixas.value?.let { it.copy(atraso = (it.atraso + delta).coerceIn(-30.0, 30.0)) }
    }

    /** secao: home, buscar, aovivo, jogos, tabela, ondemand, favoritos, radios, guia, filmes, series */
    fun saimoAbrirSecao(secao: String, rotulo: String) =
        saimoOrdem("abrirSecao", "$rotulo no NX") { put("secao", secao) }

    fun saimoBuscar(texto: String) = saimoExec(
        JSONObject().put("acao", "buscar").put("texto", texto),
        "Busca \"$texto\" no NX",
    )
    val waking = MutableStateFlow(false)
    val apps = MutableStateFlow<List<TvApp>>(emptyList())
    val channels = MutableStateFlow<List<TvChannel>>(emptyList())
    val discovering = MutableStateFlow(false)
    val discovered = MutableStateFlow<List<DiscoveredTv>>(emptyList())

    // ---------------------------------------------------------- TVs salvas (perfis)

    val perfis = MutableStateFlow(repo.perfis)
    val perfilAtualId = MutableStateFlow(repo.perfilAtualId)

    /** true = pedir o nome da TV recém-conectada (obrigatório). */
    val pedirNome = MutableStateFlow(false)
    private var uuidPendente: String? = null
    private var autoJob: kotlinx.coroutines.Job? = null
    private var procuraJob: kotlinx.coroutines.Job? = null
    /** a busca mais nova manda na tela: a anterior não apaga o resultado dela */
    @Volatile private var buscaTvId = 0
    /** por que a busca falhou (sem Wi-Fi…); null = buscou normalmente */
    val erroBusca = MutableStateFlow<String?>(null)
    private var modoAdicionar = false

    /** Nome da TV em uso (apelido), ou o modelo se ainda não tiver perfil. */
    val nomeTvAtual: String? get() = perfis.value.firstOrNull { it.id == perfilAtualId.value }?.nome

    /** Perfil salvo desta TV achada na rede; null = TV nova. */
    fun perfilDa(tv: DiscoveredTv) = repo.perfilDa(tv)

    /** A pessoa escolheu outra coisa: a conexão automática não pode passar por cima. */
    private fun pararAutomatico() {
        autoJob?.cancel()
        procuraJob?.cancel()
    }

    private fun recarregarPerfis() {
        perfis.value = repo.perfis
        perfilAtualId.value = repo.perfilAtualId
    }

    fun confirmarNome(nome: String) {
        val limpo = nome.trim()
        if (limpo.isEmpty()) return
        repo.criarPerfil(limpo, uuidPendente)
        pedirNome.value = false
        recarregarPerfis()
    }

    fun renomearPerfil(id: String, nome: String) {
        if (nome.isBlank()) return
        repo.renomearPerfil(id, nome)
        recarregarPerfis()
    }

    fun apagarPerfil(id: String) {
        val eraAtual = repo.perfilAtualId == id
        if (eraAtual) { pararAutomatico(); tv.disconnect(); apps.value = emptyList(); channels.value = emptyList() }
        repo.removerPerfil(id)
        recarregarPerfis()
        if (eraAtual) { soltarPonte(); showApps.value = false; showSettings.value = false; discover() }
    }

    /** A ponte é de uma TV só: ao trocar/remover a TV, solta a conexão para a nova poder entrar e o card não mostrar a TV antiga. */
    private fun soltarPonte() {
        ponte?.soltarConexao()
        ponteConectada.value = false
        saimoEstado.value = null
    }

    /** Troca para uma TV salva (IP novo se a descoberta achou outro). */
    fun trocarPara(id: String, ip: String? = null) {
        soltarPonte()
        val p = repo.perfis.firstOrNull { it.id == id } ?: return
        modoAdicionar = false
        pararAutomatico()
        tv.disconnect()
        apps.value = emptyList()
        channels.value = emptyList()
        showApps.value = false
        showSettings.value = false
        repo.ativarPerfil(p, ip ?: p.ip)
        recarregarPerfis()
        // TV fora da rede (desligada/em espera): manda o Wake-on-LAN e tenta
        // conectar em seguida, como o botão de ligar. Achada na rede: conecta direto.
        if (ip == null && p.macs.isNotEmpty()) powerOn()
        else viewModelScope.launch { tv.connect(repo.tvIp!!) }
    }

    /** "Adicionar TV": desconecta e abre a busca, sem apagar as salvas. */
    fun adicionarTv() {
        pararAutomatico()
        soltarPonte()
        tv.disconnect()
        apps.value = emptyList()
        channels.value = emptyList()
        showApps.value = false
        showSettings.value = false
        modoAdicionar = true
        repo.perfilAtualId = null
        repo.forgetTv()
        recarregarPerfis()
        discover()
    }

    /**
     * Na abertura / ao voltar: tenta a TV usada por último; se não responde
     * (outro local), procura na rede e liga na primeira TV salva encontrada.
     */
    fun autoConectar() {
        if (autoJob?.isActive == true || waking.value || modoAdicionar) return
        val salvos = repo.perfis
        if (salvos.isEmpty()) { if (repo.hasSavedTv) connectToSaved(); return }
        autoJob = viewModelScope.launch {
            val atual = repo.perfilAtual ?: salvos.maxByOrNull { it.ultimoUso }!!
            if (atual.ip.isNotEmpty() && tv.probeAlive(atual.ip)) {
                repo.ativarPerfil(atual); recarregarPerfis()
                tv.connect(atual.ip)
                return@launch
            }
            val achadas = procurarTvs(3000, sondar = false)
            val (p, hit) = achadas
                .mapNotNull { a -> repo.perfilDa(a)?.let { it to a } }
                .maxByOrNull { it.first.ultimoUso } ?: return@launch
            repo.ativarPerfil(p, hit.ip); recarregarPerfis()
            tv.connect(hit.ip)
        }
    }

    /** Busca na rede, mostrando cada TV assim que ela responde. */
    private suspend fun procurarTvs(timeoutMs: Long, sondar: Boolean): List<DiscoveredTv> {
        val id = ++buscaTvId
        discovering.value = true
        erroBusca.value = null
        discovered.value = emptyList()
        try {
            return Ssdp.discover(getApplication(), timeoutMs, sondar) { parcial ->
                if (id == buscaTvId) discovered.value = parcial
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (id == buscaTvId) {
                erroBusca.value = (e as? SemWifiException)?.message
                    ?: "A busca na rede falhou. Confira o Wi-Fi e tente de novo."
            }
            return emptyList()
        } finally {
            if (id == buscaTvId) discovering.value = false
        }
    }

    val savedModelName get() = repo.modelName
    val savedIp get() = repo.tvIp
    val savedMacs get() = repo.macAddresses
    val isPaired get() = repo.isPaired

    // ------------------------------------------------------------- YouTube Lounge

    val lounge = Lounge.Session(deviceId = repo.deviceId, deviceName = "Controle LG")
    val ytPaired = MutableStateFlow(repo.isYtPaired)
    val ytPairingBusy = MutableStateFlow(false)
    val ytError = MutableStateFlow<String?>(null)
    val ytLink = MutableStateFlow("")

    init {
        autoConectar()
        // ao conectar, carrega apps (pílulas Netflix/YouTube/Prime + grid)
        viewModelScope.launch {
            tv.state.collect { s ->
                if (s is TvConnectionState.Connected && apps.value.isEmpty()) loadApps()
                if (s is TvConnectionState.Connected) {
                    if (repo.perfilAtualId == null) {
                        pedirNome.value = true
                    } else {
                        repo.salvarAtualNoPerfil(); recarregarPerfis()
                        // os MACs chegam alguns segundos depois de conectar
                        launch { delay(4000); if (tv.state.value is TvConnectionState.Connected) { repo.salvarAtualNoPerfil(); recarregarPerfis() } }
                    }
                }
                // conexão caiu: fecha overlays dependentes da TV — sem
                // "fantasmas" que reaparecem ao reconectar e sem sheet
                // aberto por cima da tela de conexão
                if (s is TvConnectionState.Disconnected || s is TvConnectionState.Failed) {
                    keyboardSheet.value = false
                    numberSheet.value = false
                    showApps.value = false
                    showSettings.value = false
                    showAppPicker.value = false
                    showSaimoSheet.value = false
                    showVitrine.value = false
                }
            }
        }
        // Saimo na frente da TV: liga a ponte sozinho (sem precisar abrir o sheet)
        viewModelScope.launch {
            tv.foregroundApp.collect { app ->
                if (app == saimoAppId && tv.state.value is TvConnectionState.Connected) {
                    delay(1500) // deixa o NX terminar de abrir antes de mandar o endereço
                    if (tv.foregroundApp.value == saimoAppId) conectarPonte()
                }
            }
        }
        // sessão do Lounge sobe junto se já pareado
        startLoungeIfPaired()
        // TV desvinculada do YouTube: volta para a tela de pareamento
        viewModelScope.launch {
            lounge.unlinked.collect { if (it) ytPaired.value = false }
        }
    }

    private fun startLoungeIfPaired() {
        val sid = repo.ytScreenId ?: return
        lounge.start(
            Lounge.Screen(
                screenId = sid,
                loungeToken = repo.ytToken ?: "",
                name = repo.ytName ?: "TV",
                expiration = repo.ytExpiration,
            )
        )
    }

    fun pairYouTube(code: String) {
        viewModelScope.launch {
            ytPairingBusy.value = true
            ytError.value = null
            try {
                withContext(Dispatchers.IO) {
                    val s = Lounge.pairWithCode(TvNetwork.internet, code)
                    repo.ytScreenId = s.screenId
                    repo.ytToken = s.loungeToken
                    repo.ytName = s.name
                    repo.ytExpiration = s.expiration
                }
                ytPaired.value = true
                startLoungeIfPaired()
            } catch (e: Exception) {
                ytError.value = e.message ?: "Falha ao parear"
            } finally {
                ytPairingBusy.value = false
            }
        }
    }

    fun unpairYouTube() {
        lounge.stop()
        repo.unpairYouTube()
        ytPaired.value = false
        ytError.value = null
    }

    fun toggleYouTubeOverlay() {
        showYouTube.value = !showYouTube.value
    }

    fun closeYouTubeOverlay() {
        showYouTube.value = false
    }

    /**
     * Extrai o videoId de um link (watch?v=, youtu.be/, shorts/, live/)
     * ou aceita um ID cru de 11 caracteres.
     */
    private fun extractVideoId(input: String): String? {
        val s = input.trim()
        Regex("[?&]v=([A-Za-z0-9_-]{11})").find(s)?.let { return it.groupValues[1] }
        Regex("youtu\\.be/([A-Za-z0-9_-]{11})").find(s)?.let { return it.groupValues[1] }
        Regex("/shorts/([A-Za-z0-9_-]{11})").find(s)?.let { return it.groupValues[1] }
        Regex("/live/([A-Za-z0-9_-]{11})").find(s)?.let { return it.groupValues[1] }
        if (Regex("^[A-Za-z0-9_-]{11}$").matches(s)) return s
        return null
    }

    /** Toca o vídeo na TV: envia setPlaylist imediatamente e retenta (até 5x)
     *  até a TV confirmar com um evento loungeStatus. */
    fun playVideoOnTv(videoId: String) {
        viewModelScope.launch {
            ytError.value = null
            // abre o YouTube na TV (se já estiver aberto, só traz à frente)
            launchTv { tv.launchApp("youtube.leanback.v4") }

            val params = linkedMapOf(
                "videoId" to videoId,
                "currentTime" to "0",
                "currentIndex" to "-1",
                "audioOnly" to "false",
                "listId" to "",
            )
            val marca = lounge.lastLoungeStatusMs
            var tentativas = 0
            while (tentativas < 5) {
                lounge.command("setPlaylist", params)
                tentativas++
                // espera confirmação da TV (loungeStatus chega quando o app
                // recebe o comando / muda de estado); 1ª espera curta para
                // YouTube já aberto responder instantâneo
                val esperaTotal = if (tentativas == 1) 1800L else 3500L
                var confirmado = false
                var espera = 0
                while (espera < esperaTotal) {
                    delay(250)
                    espera += 250
                    if (lounge.lastLoungeStatusMs > marca) {
                        confirmado = true
                        break
                    }
                }
                if (confirmado) return@launch
            }
            ytError.value = "A TV não confirmou. Abra o YouTube na TV e tente de novo."
        }
    }

    fun playYouTubeOnTv(link: String) {
        val videoId = extractVideoId(link)
        if (videoId == null) {
            ytError.value = "Cole um link válido do YouTube (ou o ID do vídeo)"
            return
        }
        playVideoOnTv(videoId)
    }

    // ------------------------------------------------- busca no YouTube

    data class YtResult(
        val videoId: String,
        val title: String,
        val channel: String,
        val thumb: String,
    )

    val ytApiKey = MutableStateFlow(repo.ytApiKey ?: "")
    val ytSearching = MutableStateFlow(false)
    val ytResults = MutableStateFlow<List<YtResult>>(emptyList())
    val ytVoiceText = MutableStateFlow("")
    val voiceStatus = MutableStateFlow<String?>(null)

    fun setYtApiKey(v: String) {
        ytApiKey.value = v
        repo.ytApiKey = v.trim().ifEmpty { null }
    }

    /**
     * Busca no YouTube (Data API v3) — usada pela pesquisa por voz e pelo
     * campo de busca. Resultados ficam na tela principal; um toque toca na TV.
     */
    fun searchYouTube(query: String) {
        val key = ytApiKey.value.trim()
        if (key.isEmpty()) {
            ytError.value = "Configure a chave da API para buscar"
            return
        }
        viewModelScope.launch {
            ytSearching.value = true
            ytError.value = null
            try {
                ytResults.value = consultarYouTube(query, key, 50)
            } catch (e: Exception) {
                ytError.value = "Busca falhou: ${e.message}"
            } finally {
                ytSearching.value = false
            }
        }
    }

    private suspend fun consultarYouTube(query: String, key: String, max: Int): List<YtResult> {
        val url =
            "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=$max" +
                "&q=" + java.net.URLEncoder.encode(query, "UTF-8") + "&key=$key"
        val req = okhttp3.Request.Builder().url(url).build()
        return withContext(Dispatchers.IO) {
            TvNetwork.internet.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (!resp.isSuccessful) throw IOException("busca: HTTP ${resp.code} — ${body.take(200)}")
                val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                val out = ArrayList<YtResult>()
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val id = item.optJSONObject("id")?.optString("videoId") ?: continue
                    val sn = item.optJSONObject("snippet") ?: continue
                    val title = sn.optString("title").ifEmpty { "sem título" }
                    val channel = sn.optString("channelTitle").ifEmpty { "" }
                    val thumb = sn.optJSONObject("thumbnails")
                        ?.optJSONObject("medium")?.optString("url")
                        ?: "https://i.ytimg.com/vi/$id/mqdefault.jpg"
                    out.add(YtResult(id, title, channel, thumb))
                }
                out
            }
        }
    }

    /** YouTube na busca universal: só quando a pessoa fala ou confirma (cada busca gasta cota da API). */
    private fun vitrineBuscarYoutube(q: String) {
        val key = ytApiKey.value.trim()
        if (key.isEmpty()) {
            vitrineYt.value = emptyList()
            return
        }
        ytJob?.cancel()
        ytJob = viewModelScope.launch {
            vitrineYtBuscando.value = true
            try {
                vitrineYt.value = consultarYouTube(q, key, 8)
            } catch (_: Exception) {
                vitrineYt.value = emptyList()
            } finally {
                vitrineYtBuscando.value = false
            }
        }
    }

    // --------------------------------------------- assistente de voz na home

    /**
     * Interpreta a fala da tela principal:
     * - "…no youtube" → busca universal (resultados na folha de busca, não na home)
     * - "abrir X" / "…no/na X" → abre o app correspondente na TV
     * - qualquer outra fala → busca no YouTube por padrão
     */
    fun handleVoiceCommand(spoken: String) {
        val s = spoken.trim()
        if (s.isEmpty()) return
        ytVoiceText.value = s
        val low = s.lowercase()

        // 1) busca explícita no YouTube: "notícias do flamengo no youtube"
        val idxYt = low.lastIndexOf("no youtube")
        if (idxYt >= 0) {
            val query = s.substring(0, idxYt).trim().ifEmpty { s }
            voiceStatus.value = "Buscando \"$query\""
            abrirBuscaUniversal(query)
            return
        }

        // 1.5) NX Connect: "abrir nx", "ver globo rj no nx", "assistir filme no nx",
        //      "buscar patrulha canina no nx", "canal band no nx". ("saimo" ainda vale, por costume.)
        val lowNx = Regex("(?<![a-z0-9])(nx connect|nxconnect|n x|enx|nx|saimo)(?![a-z0-9])").replace(low, "nx")
        if (Regex("(?<![a-z0-9])nx(?![a-z0-9])").containsMatchIn(lowNx)) {
            val rest0 = lowNx
                .replace(Regex("(?<![a-z0-9])(no|na|do|da|de|pelo|pela|em|com) nx(?![a-z0-9])"), " ")
                .replace(Regex("(?<![a-z0-9])nx(?![a-z0-9])"), " ")
                .replace(Regex(" +"), " ")
                .trim()
            val verbo = listOf("abrir", "ver", "assistir", "colocar", "buscar", "procurar", "pesquisar", "canal")
                .firstOrNull { rest0 == it || rest0.startsWith("$it ") }
            val rest = (if (verbo != null) rest0.removePrefix(verbo) else rest0).trim()
            val canalConhecido = canalPorFala(rest)
            when {
                rest.isEmpty() -> {
                    voiceStatus.value = "Abrindo NX Connect na TV"
                    abrirSaimo()
                    closeVitrine()
                }
                verbo == "canal" || canalConhecido != null ||
                    (vitrineCanais.value.isEmpty() && (verbo == "ver" || verbo == "colocar")) -> {
                    val nome = canalConhecido ?: rest
                    voiceStatus.value = "Canal \"$nome\" no NX"
                    saimoAbrirCanal(nome)
                    closeVitrine()
                }
                else -> {
                    voiceStatus.value = "Buscando \"$rest\""
                    abrirBuscaUniversal(rest)
                }
            }
            return
        }

        // 2) "abrir X" → tenta abrir o app correspondente na TV
        if (low.startsWith("abrir ")) {
            val nome = s.substring(6).trim()
            val alvo = findAppByName(nome)
            if (alvo != null) {
                voiceStatus.value = "Abrindo ${alvo.title} na TV…"
                abrirAppTv(alvo)
                return
            }
            voiceStatus.value = "Não encontrei o app \"$nome\" na TV — buscando"
            abrirBuscaUniversal(nome)
            return
        }

        // 3) "…no/na <app>" → abre o app citado
        val alvo = findAppByMarker(low)
        if (alvo != null) {
            voiceStatus.value = "Abrindo ${alvo.title} na TV…"
            abrirAppTv(alvo)
            return
        }

        // 4) padrão: busca universal no celular (Saimo se houver, YouTube e apps da TV)
        voiceStatus.value = "Buscando \"$s\""
        abrirBuscaUniversal(s)
    }

    private fun findAppByName(nome: String): TvApp? {
        val alvo = nome.lowercase().trim()
        // compara SÓ com o título do app — o id (com.webos.app...) tem termos
        // genéricos ("app", "webos") que casavam com qualquer fala de 3+ letras
        return apps.value.firstOrNull { app ->
            val chave = app.title.lowercase()
            chave.contains(alvo) || alvo.split(" ").any { it.length > 2 && chave.contains(it) }
        }
    }

    private fun findAppByMarker(low: String): TvApp? {
        listOf(" no ", " na ", " em ", " pelo ", " pela ").forEach { marker ->
            val idx = low.lastIndexOf(marker)
            if (idx >= 0) {
                val nome = low.substring(idx + marker.length).trim()
                findAppByName(nome)?.let { return it }
            }
        }
        return null
    }

    // ------------------------------------------------- atualizações

    val updatesState = Updates.state

    fun checkUpdates() {
        viewModelScope.launch {
            try {
                Updates.check(getApplication(), TvNetwork.internet, UPDATE_REPO)
            } catch (_: Exception) {
                // erro já exposto em updatesState
            }
        }
    }

    fun installUpdate() = Updates.install(getApplication(), TvNetwork.internet)

    fun installedVersion(): String = Updates.installedName(getApplication())

    // ------------------------------------------------------------- conexão

    /**
     * Chamado quando o usuário volta para o app:
     * - Connected: valida com ping curto — detecta socket zumbi que voltou
     *   do segundo plano e reconecta sem spinner
     * - Disconnected/Failed: reconecta se a TV responder na rede (2s de sonda,
     *   sem spinner contra TV desligada)
     * - Connecting/pareamento em curso: não mexe
     */
    fun onAppResume() {
        if (!repo.hasSavedTv) return
        if (waking.value) return
        val state = tv.state.value
        if (state is TvConnectionState.Connecting ||
            state is TvConnectionState.WaitingPin ||
            state is TvConnectionState.WaitingPairing
        ) return
        if (repo.perfis.isNotEmpty() && (state is TvConnectionState.Disconnected || state is TvConnectionState.Failed)) {
            autoConectar()
            return
        }
        viewModelScope.launch { tv.ensureAlive() }
    }

    fun connectToSaved() {
        val ip = repo.tvIp ?: return
        viewModelScope.launch { tv.connect(ip) }
    }

    fun connectTo(ip: String) {
        val alvo = ip.trim()
        modoAdicionar = false
        pararAutomatico()
        tv.disconnect() // larga qualquer tentativa em andamento com outra TV
        val achada = discovered.value.firstOrNull { it.ip == alvo } ?: DiscoveredTv(alvo, null)
        val uuid = achada.uuid
        viewModelScope.launch {
            val salvo = repo.perfilDa(achada)
            if (salvo != null) {
                repo.ativarPerfil(salvo, alvo)
            } else if (repo.perfilAtualId != null || alvo != repo.tvIp) {
                repo.iniciarTvNova(alvo)   // TV nova: não herda chave/MAC da anterior
                uuidPendente = uuid
            } else {
                repo.tvIp = alvo
                uuidPendente = uuid
            }
            recarregarPerfis()
            tv.connect(alvo)
        }
    }

    fun discover() {
        procuraJob?.cancel()
        procuraJob = viewModelScope.launch { procurarTvs(5000, sondar = true) }
    }

    /** Envia o código numérico exibido na TV (pareamento PIN) */
    fun submitPin(pin: String) {
        viewModelScope.launch { tv.submitPin(pin) }
    }

    /** Desliga a TV (o socket cai e o app entra no modo "TV desligada") */
    fun powerOff() = launchTv { tv.powerOff() }

    private var wakingCancelled = false

    fun cancelWaking() {
        wakingCancelled = true
        // derruba a tentativa de conexão em andamento — o cancelamento é
        // imediato, não espera o fim do ciclo atual
        tv.disconnect()
    }

    /**
     * Liga a TV: magic packets nos MACs aprendidos + tentativas de conexão.
     * Se a TV está em Quick Start+ (rede viva, tela apagada), ao conectar
     * enviamos `system/turnOn` para acender o painel.
     */
    fun powerOn() {
        viewModelScope.launch {
            waking.value = true
            wakingCancelled = false
            try {
                val macs = repo.macAddresses
                val ip = repo.tvIp ?: return@launch

                var attempts = 0
                while (!wakingCancelled && attempts < 4) {
                    if (macs.isNotEmpty()) Wol.wake(macs, ip)
                    delay(1200)
                    if (wakingCancelled) break
                    tv.connect(ip)
                    if (tv.state.value is TvConnectionState.Connected) {
                        // conectou em espera (Quick Start+): acende a tela
                        tv.turnOn()
                        return@launch
                    }
                    delay(2500)
                    attempts++
                }
            } finally {
                waking.value = false
                // não conectou: volta para o estado "TV desligada" (sem Failed preso)
                if (tv.state.value !is TvConnectionState.Connected) {
                    tv.disconnect()
                }
            }
        }
    }

    // ------------------------------------------------------------- overlays

    fun openKeyboardSheet() {
        keyboardSheet.value = true
        // alguns firmwares exigem o registro do teclado remoto antes do texto
        launchTv { tv.subscribeImeKeyboard() }
    }

    fun closeKeyboardSheet() {
        keyboardSheet.value = false
    }

    fun openNumberSheet() {
        numberSheet.value = true
    }

    fun closeNumberSheet() {
        numberSheet.value = false
    }

    fun toggleAppsOverlay() {
        showApps.value = !showApps.value
        if (showApps.value) loadApps()
    }

    fun closeAppsOverlay() {
        showApps.value = false
    }

    fun toggleSettingsOverlay() {
        showSettings.value = !showSettings.value
    }

    fun closeSettingsOverlay() {
        showSettings.value = false
    }

    // ------------------------------------------------------------- comandos

    fun sendButton(name: String) = launchTv { tv.button(name) }

    /**
     * OK segurado. Com o NX Connect aberto na TV e a ponte ligada, pede o menu de opções
     * (o mesmo do OK longo do controle da LG). Se a TV não abrir menu, vale como OK normal.
     */
    fun okLongo() = launchTv {
        if (tv.foregroundApp.value == saimoAppId && ponte?.conectado() == true) {
            // dentro do NX Connect: menu de opções (se a tela não tiver, não faz nada)
            saimoPerguntar("okLongo")
            return@launchTv
        }
        // fora dele (tela inicial da LG, outros apps): segura o clique até soltar o dedo
        okSegurando = true
        tv.segurarOk(true)
    }

    /** Dedo saiu do OK depois de um OK longo: solta o clique que está sendo segurado na TV. */
    fun okLongoSolto() = launchTv {
        if (okSegurando) {
            okSegurando = false
            tv.segurarOk(false)
        }
    }

    @Volatile private var okSegurando = false
    fun volumeUp() = launchTv { tv.volumeUp() }
    fun volumeDown() = launchTv { tv.volumeDown() }
    fun setVolume(v: Int) = launchTv { tv.setVolume(v) }
    fun toggleMute() = launchTv { tv.setMute(!tv.volume.value.muted) }
    fun channelUp() = launchTv { tv.channelUp() }
    fun channelDown() = launchTv { tv.channelDown() }
    fun mediaPlay() = launchTv { tv.mediaPlay() }
    fun mediaPause() = launchTv { tv.mediaPause() }
    fun mediaRewind() = launchTv { tv.mediaRewind() }
    fun mediaForward() = launchTv { tv.mediaForward() }
    fun pointerMove(dx: Int, dy: Int) = launchTv { tv.pointer.move(dx, dy) }
    fun pointerScroll(dx: Int, dy: Int) = launchTv { tv.pointer.scroll(dx, dy) }
    fun pointerClick() = launchTv { tv.pointer.click() }

    fun launchApp(appId: String) = launchTv { tv.launchApp(appId) }
    fun openChannel(channelId: String) = launchTv { tv.openChannel(channelId) }

    /** Digitação ao vivo: insere o trecho novo no campo em foco na TV */
    fun insertTvText(delta: String) = launchTv {
        if (delta.isNotEmpty()) tv.insertText(delta)
    }

    /** Apaga N caracteres do campo na TV */
    fun deleteTvChars(count: Int) = launchTv {
        if (count > 0) tv.deleteCharacters(count)
    }

    /** Envia Enter (submete a busca) na TV */
    fun submitTvEnter() = launchTv { tv.sendEnterKey() }

    fun backspaceTv() = launchTv { tv.deleteCharacters(1) }

    // ------------------------------------------------------------- dados

    fun loadApps() = viewModelScope.launch {
        apps.value = tv.listApps()
    }

    fun loadChannels() = viewModelScope.launch {
        channels.value = tv.listChannels()
    }

    // ------------------------------------------------------------- ajustes

    /** "Trocar de TV": solta a atual mas mantém as TVs salvas. */
    fun forgetTv() = adicionarTv()

    private fun launchTv(block: suspend () -> Unit) {
        if (tv.state.value !is TvConnectionState.Connected) return
        viewModelScope.launch { block() }
    }

    companion object {
        /** repositório das releases — o atualizador consulta releases/latest daqui */
        private const val UPDATE_REPO = "michellcosta/controle-lg"
    }
}

data class FilaVitrine(val titulo: String, val itens: List<ItemVitrine>)
data class CanalTv(val nome: String, val logo: String, val categoria: String)
data class CategoriaTv(val nome: String, val n: Int)

data class ItemVitrine(
    val titulo: String,
    val tipo: String, // "movie", "series" ou "channel"
    val ano: Int,
    val capa: String,
    val sinopse: String,
    val categoria: String,
    /** canais, filmes, series, animes, doramas, novelas, kids (Saimo 2.1.19+); vazio na TV antiga. */
    val secao: String = "",
)

data class ItemEmAndamento(val item: ItemVitrine, val pos: Int, val dur: Int, val temporada: Int, val episodio: Int)

data class ProgramaTv(val titulo: String, val ini: Long, val fim: Long, val desc: String = "")

/** O que passa agora e o que vem a seguir num canal; [validoAte] só vale para "sem guia" (tenta de novo depois). */
data class EpgCanal(val agora: ProgramaTv?, val seguinte: ProgramaTv?, val validoAte: Long = 0L)

data class ProgramaCanal(val canal: String, val logo: String, val categoria: String, val titulo: String, val ini: Long, val fim: Long)

data class CanalAgora(
    val canal: String,
    val logo: String,
    val agora: String,
    val proximo: String,
    val progresso: Float,
)

data class RadioTv(val nome: String, val logo: String, val estilo: String, val fav: Boolean)

data class JogoHoje(
    val casa: String,
    val fora: String,
    val liga: String,
    val estado: String, // "pre", "in", "post"
    val resumo: String,
    val placar: String,
    val canal: String,
    val inicio: Long,
    val casaLogo: String = "",
    val foraLogo: String = "",
    val ligaLogo: String = "",
    val canalLogo: String = "",
    val fim: Long = 0,
)

data class DetalheTv(
    val titulo: String,
    val tipo: String,
    val ano: Int = 0,
    val capa: String = "",
    val sinopse: String = "",
    val generos: String = "",
    val nota: Double = 0.0,
    val classificacao: String = "",
    val favorito: Boolean = false,
    val audios: List<String> = emptyList(),
    val fontes: Int = 0,
    val episodios: List<EpisodioTv> = emptyList(),
    val carregado: Boolean = false,
)
data class EpisodioTv(val i: Int, val temporada: Int, val numero: Int, val titulo: String)
data class EpisodiosTv(val serie: String, val atual: Int, val lista: List<EpisodioTv>)
data class FonteTv(val i: Int, val rotulo: String, val ativa: Boolean)
data class LegendaTv(val id: String, val rotulo: String, val ativa: Boolean)
data class FaixasTv(
    val fontes: List<FonteTv>,
    val legendas: List<LegendaTv>,
    val legendaLigada: Boolean,
    val atraso: Double,
    val podeLegenda: Boolean,
)
data class ContinuarAssistindo(val titulo: String, val pos: Int, val dur: Int, val capa: String)
