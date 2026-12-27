package com.nandohypesoft.comav.ui.home

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.nandohypesoft.comav.model.Ensaio
import com.nandohypesoft.comav.model.EscalaCulto
import com.nandohypesoft.comav.model.TipoFuncaoEquipe
import com.nandohypesoft.comav.ui.MainViewModel
import com.nandohypesoft.comav.ui.TelaDestino
import com.nandohypesoft.comav.ui.components.DialogPerfilUsuario
import com.nandohypesoft.comav.ui.culto.CalendarioEscalaMusicosDialog
import com.nandohypesoft.comav.ui.culto.SeletorMusicoSpinner
import com.nandohypesoft.comav.util.NotificacaoManager
import com.nandohypesoft.comav.util.SaudacaoUtil
import com.nandohypesoft.comav.util.YouTubeUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val temaEscuro by viewModel.temaEscuro.collectAsState()
    val escalas by viewModel.escalas.collectAsState()
    val ensaios by viewModel.ensaios.collectAsState()
    val mostrarEstatisticas by viewModel.mostrarEstatisticas.collectAsState()
    val consulta by viewModel.consulta.collectAsState()
    val tipoFuncaoEquipe by viewModel.tipoFuncaoEquipe.collectAsState()
    val nomeUsuario by viewModel.nomeUsuario.collectAsState()

    val ehDevExcecao = remember(nomeUsuario) {
        nomeUsuario.trim().uppercase().contains("FERNANDO")
    }

    val podeAcessarAdmin = tipoFuncaoEquipe == TipoFuncaoEquipe.ADMIN_LIDER || ehDevExcecao
    val podeCadastrarCulto = tipoFuncaoEquipe == TipoFuncaoEquipe.MINISTRO_CANTOR || tipoFuncaoEquipe == TipoFuncaoEquipe.ADMIN_LIDER || ehDevExcecao || tipoFuncaoEquipe == TipoFuncaoEquipe.NAO_DEFINIDO
    val podeVerCifras = tipoFuncaoEquipe == TipoFuncaoEquipe.MUSICO || tipoFuncaoEquipe == TipoFuncaoEquipe.ADMIN_LIDER || ehDevExcecao || tipoFuncaoEquipe == TipoFuncaoEquipe.NAO_DEFINIDO

    var mostrarDialogPerfil by remember { mutableStateOf(false) }
    var mostrarDialogSimulacaoNotificacoes by remember { mutableStateOf(false) }
    var mostrarDialogoCompartilharQr by remember { mutableStateOf(false) }
    var mostrarLeitorQrCode by remember { mutableStateOf(false) }
    var mostrarGerenciadorCultos by remember { mutableStateOf(false) }
    var mostrarGerenciadorEscalaMusicos by remember { mutableStateOf(false) }
    var mostrarCalendarioMusicos by remember { mutableStateOf(false) }
    var escalaParaDetalhes by remember { mutableStateOf<EscalaCulto?>(null) }
    var ensaioParaExcluir by remember { mutableStateOf<Ensaio?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val formatoData = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val formatoDisplay = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    val launcherExportarBackup = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportarBackup(context, it) }
    }

    val launcherPermissaoNotificacao = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        viewModel.consultarEPersistirPerfilDispositivoFirebase(context)
    }

    LaunchedEffect(Unit) {
        viewModel.mensagemAlerta.collect { msg ->
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                viewModel.limparAlerta()
            }
        }
    }

    LaunchedEffect(nomeUsuario) {
        if (nomeUsuario.isNotBlank()) {
            viewModel.exibirSaudacaoInicialSeNecessario(nomeUsuario)
        }
    }

    LaunchedEffect(mostrarDialogSimulacaoNotificacoes) {
        if (mostrarDialogSimulacaoNotificacoes && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launcherPermissaoNotificacao.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var perfilJaDefinido by remember { mutableStateOf(false) }

    LaunchedEffect(tipoFuncaoEquipe) {
        if (tipoFuncaoEquipe == TipoFuncaoEquipe.NAO_DEFINIDO) {
            if (!perfilJaDefinido) {
                mostrarDialogPerfil = true
            }
        } else {
            perfilJaDefinido = true
            mostrarDialogPerfil = false
            viewModel.iniciarAgendadorWorkManager(context)
        }
    }

    if (mostrarDialogPerfil || (!perfilJaDefinido && tipoFuncaoEquipe == TipoFuncaoEquipe.NAO_DEFINIDO && nomeUsuario.isBlank())) {
        DialogPerfilUsuario(
            funcaoAtual = tipoFuncaoEquipe,
            nomeAtual = nomeUsuario,
            onConfirmar = { novaFuncao, novoNome ->
                perfilJaDefinido = true
                mostrarDialogPerfil = false
                viewModel.salvarPerfilENomeUsuario(context, novaFuncao, novoNome)
            },
            onDismiss = {
                mostrarDialogPerfil = false
            }
        )
    }

    // Painel Administrativo agora é uma tela separada

    // Diálogo Gerenciar Escala de Músicos (Exclusivo Administrador)
    if (mostrarGerenciadorEscalaMusicos) {
        var escalaSelecionada by remember { mutableStateOf<EscalaCulto?>(escalas.firstOrNull()) }
        var tecladistaEdicao by remember(escalaSelecionada) { mutableStateOf(escalaSelecionada?.tecladista ?: "") }
        var violonistaEdicao by remember(escalaSelecionada) { mutableStateOf(escalaSelecionada?.violonista ?: "") }
        var bateristaEdicao by remember(escalaSelecionada) { mutableStateOf(escalaSelecionada?.baterista ?: "") }

        val opcoesTeclado = listOf("Selecione...", "Fernando", "Agnaldo", "Outro...")
        val opcoesViolao = listOf("Selecione...", "Fernando", "Victor", "Daniel", "Outro...")
        val opcoesBateria = listOf("Selecione...", "Victor", "Felipe", "Outro...")

        AlertDialog(
            onDismissRequest = { mostrarGerenciadorEscalaMusicos = false },
            title = { Text("Escala de Músicos (Líder / Desenvolvedor)") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Selecione o culto/data para cadastrar a equipe instrumental:", fontSize = 13.sp)

                    if (escalas.isEmpty()) {
                        Text("Nenhum culto agendado cadastrado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        escalas.forEach { e ->
                            val ehSelecionado = escalaSelecionada?.id == e.id
                            Surface(
                                onClick = {
                                    escalaSelecionada = e
                                    tecladistaEdicao = e.tecladista
                                    violonistaEdicao = e.violonista
                                    bateristaEdicao = e.baterista
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (ehSelecionado) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${e.diaSemana} — ${e.dataCulto}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (ehSelecionado) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Ministro: ${e.nomeMinistro}",
                                            fontSize = 12.sp,
                                            color = if (ehSelecionado) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (ehSelecionado) {
                                        Text("✓ Selecionado", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        if (escalaSelecionada != null) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            SeletorMusicoSpinner(
                                label = "Teclado",
                                icone = "🎹",
                                musicoSelecionado = tecladistaEdicao,
                                opcoesMusicos = opcoesTeclado,
                                onMusicoSelecionado = { tecladistaEdicao = it }
                            )

                            SeletorMusicoSpinner(
                                label = "Violão",
                                icone = "🎸",
                                musicoSelecionado = violonistaEdicao,
                                opcoesMusicos = opcoesViolao,
                                onMusicoSelecionado = { violonistaEdicao = it }
                            )

                            SeletorMusicoSpinner(
                                label = "Bateria",
                                icone = "🥁",
                                musicoSelecionado = bateristaEdicao,
                                opcoesMusicos = opcoesBateria,
                                onMusicoSelecionado = { bateristaEdicao = it }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val esc = escalaSelecionada
                        if (esc != null) {
                            val escAtualizada = esc.copy(
                                tecladista = tecladistaEdicao.trim(),
                                violonista = violonistaEdicao.trim(),
                                baterista = bateristaEdicao.trim()
                            )
                            viewModel.salvarEscalaCulto(escala = escAtualizada, context = context, onSuccess = {})
                        }
                        mostrarGerenciadorEscalaMusicos = false
                    },
                    enabled = escalaSelecionada != null
                ) {
                    Text("Salvar Escala")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarGerenciadorEscalaMusicos = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Diálogo Detalhes da Equipe
    if (escalaParaDetalhes != null) {
        val esc = escalaParaDetalhes!!
        val musicoData = viewModel.obterEscalaMusicoPorDataSync(esc.dataCulto)
        val tecladistaFinal = esc.tecladista.ifBlank { musicoData?.tecladista ?: "" }
        val violonistaFinal = esc.violonista.ifBlank { musicoData?.violonista ?: "" }
        val bateristaFinal = esc.baterista.ifBlank { musicoData?.baterista ?: "" }

        AlertDialog(
            onDismissRequest = { escalaParaDetalhes = null },
            title = { Text("Detalhes da Equipe") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Culto: ${esc.diaSemana} (${esc.dataCulto})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "🎼 Dirigente / Ministro: ${esc.nomeMinistro.ifBlank { "Não informado" }}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Text(
                        text = "Escala de Instrumentistas:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🎹 Teclado:", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            text = tecladistaFinal.ifBlank { "Não escalado" },
                            fontSize = 14.sp,
                            fontWeight = if (tecladistaFinal.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
                            color = if (tecladistaFinal.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🎸 Violão:", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            text = violonistaFinal.ifBlank { "Não escalado" },
                            fontSize = 14.sp,
                            fontWeight = if (violonistaFinal.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
                            color = if (violonistaFinal.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🥁 Bateria:", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            text = bateristaFinal.ifBlank { "Não escalado" },
                            fontSize = 14.sp,
                            fontWeight = if (bateristaFinal.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
                            color = if (bateristaFinal.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { escalaParaDetalhes = null }) {
                    Text("Fechar")
                }
            }
        )
    }

    // Diálogo Gerenciar / Excluir Cultos
    if (mostrarGerenciadorCultos) {
        AlertDialog(
            onDismissRequest = { mostrarGerenciadorCultos = false },
            title = { Text("Gerenciar Cultos Agendados") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().height(400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (escalas.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Nenhum culto agendado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(escalas, key = { it.id }) { escala ->
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = "Ministro: ${escala.nomeMinistro}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(text = "Data: ${escala.dataCulto} (${escala.diaSemana})", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { viewModel.excluirCulto(escala.id) }) {
                                            Text("Excluir", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarGerenciadorCultos = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    // Diálogo QR Code Sincronização & Backup
    val versaoBancoLocal by viewModel.versaoBancoLocal.collectAsState()
    var qrPayload by remember { mutableStateOf("") }

    LaunchedEffect(mostrarDialogoCompartilharQr) {
        if (mostrarDialogoCompartilharQr) {
            viewModel.gerarPayloadQrCodeBackup { payload, versao ->
                qrPayload = payload
            }
        }
    }

    if (mostrarDialogoCompartilharQr) {
        val qrBitmap = remember(qrPayload) {
            if (qrPayload.isBlank()) null
            else try {
                val bitMatrix = QRCodeWriter().encode(qrPayload, BarcodeFormat.QR_CODE, 512, 512)
                val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.RGB_565)
                for (x in 0 until 512) {
                    for (y in 0 until 512) {
                        bmp.setPixel(x, y, if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                    }
                }
                bmp
            } catch (_: Exception) { null }
        }

        AlertDialog(
            onDismissRequest = { mostrarDialogoCompartilharQr = false },
            title = { Text("📱 Sincronização e Backup QR Code") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Versão do Banco Local: v$versaoBancoLocal",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR Code de Backup",
                            modifier = Modifier.size(200.dp)
                        )
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    }

                    Text(
                        text = "Aparelhos desatualizados podem escanear este QR Code para receber o banco na versão v$versaoBancoLocal.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mostrarDialogoCompartilharQr = false
                        mostrarLeitorQrCode = true
                    }
                ) {
                    Text("📷 Importar Banco (Escanear QR)")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoCompartilharQr = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    if (mostrarLeitorQrCode) {
        com.nandohypesoft.comav.ui.QrCodeScannerDialog(
            onScanResult = { scannedResult ->
                mostrarLeitorQrCode = false
                viewModel.importarBackupTexto(scannedResult)
            },
            onDismiss = { mostrarLeitorQrCode = false }
        )
    }

    if (ensaioParaExcluir != null) {
        val ensaioAlvo = ensaioParaExcluir!!
        val dataExibicaoAlvo = try {
            val d = formatoData.parse(ensaioAlvo.dataEnsaio)
            if (d != null) formatoDisplay.format(d) else ensaioAlvo.dataEnsaio
        } catch (_: Exception) {
            ensaioAlvo.dataEnsaio
        }

        AlertDialog(
            onDismissRequest = { ensaioParaExcluir = null },
            title = { Text("🗑️ Excluir Ensaio") },
            text = {
                Text(
                    text = "Deseja realmente excluir permanentemente o ensaio de ${ensaioAlvo.diaSemana} ($dataExibicaoAlvo)?",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.excluirEnsaio(ensaioAlvo)
                        ensaioParaExcluir = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Excluir Ensaio")
                }
            },
            dismissButton = {
                TextButton(onClick = { ensaioParaExcluir = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (mostrarCalendarioMusicos) {
        CalendarioEscalaMusicosDialog(
            viewModel = viewModel,
            onDismiss = { mostrarCalendarioMusicos = false }
        )
    }

    if (mostrarDialogSimulacaoNotificacoes) {
        AlertDialog(
            onDismissRequest = { mostrarDialogSimulacaoNotificacoes = false },
            title = {
                Text("🔔 Teste e Simulação de Notificações", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Clique nos botões abaixo para disparar as notificações no seu aparelho e simular os cenários em tempo real:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            NotificacaoManager.dispararNotificacaoLocal(
                                context = context,
                                titulo = "⚠️ Lembrete de Agendamento do Culto!",
                                mensagem = "Ministro, você tem culto agendado para o próximo domingo. Por favor, informe os louvores até terça-feira!",
                                notificationId = 8001
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Text("1. Simular Alerta para Ministro (Pendência)", color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            NotificacaoManager.notificarAvisoMusicosNovoCulto(
                                context = context,
                                nomeMinistro = "FERNANDO",
                                diaSemanaCulto = "Domingo"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Text("2. Simular Alerta para Músicos (Novo Culto)", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val funcao = tipoFuncaoEquipe
                            NotificacaoManager.verificarEAgendarAlertas(
                                context = context,
                                funcaoUsuario = if (funcao == TipoFuncaoEquipe.NAO_DEFINIDO) TipoFuncaoEquipe.MINISTRO_CANTOR else funcao,
                                escalasCulto = viewModel.escalas.value,
                                escalasMusicosMap = viewModel.escalasMusicosDatas.value
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("3. Executar Regra de Checagem do Mês", fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("⚙️ Configurações de Notificação do Android", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarDialogSimulacaoNotificacoes = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = "COMAV Cifras", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(text = "Gestão de Louvores e Repertório", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { mostrarDialogoCompartilharQr = true }) {
                            Icon(imageVector = Icons.Default.QrCode, contentDescription = "QR", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (podeAcessarAdmin) {
                            IconButton(onClick = { viewModel.navegarPara(com.nandohypesoft.comav.ui.TelaDestino.CONFIGURACOES_ADMIN) }) {
                                Icon(imageVector = Icons.Default.Settings, contentDescription = "Configurações", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Switch(
                            checked = temaEscuro,
                            onCheckedChange = { viewModel.alterarTema(it) }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Barra de Pesquisa Rápida no Topo
            OutlinedTextField(
                value = consulta,
                onValueChange = { 
                    viewModel.atualizarConsulta(it)
                    if (it.isNotBlank()) {
                        viewModel.navegarPara(TelaDestino.LISTA_CIFRAS)
                    }
                },
                placeholder = { 
                    Text(
                        text = "Pesquisa rápida (#12, título ou trecho)...",
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    ) 
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (nomeUsuario.isNotBlank() && tipoFuncaoEquipe != TipoFuncaoEquipe.NAO_DEFINIDO) {
                val ehMulher = remember(nomeUsuario) { SaudacaoUtil.ehMulher(nomeUsuario) }
                val textoLogado = if (ehMulher) "Você está logada como" else "Você está logado como"

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("👤", fontSize = 20.sp)
                        Column {
                            Text(
                                text = "$textoLogado:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "${tipoFuncaoEquipe.titulo} — $nomeUsuario",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Visualização de Membros Conectados Agora (Estilo Rede Social para Líder/Admin)
            val mostrarPainelConectados by viewModel.mostrarPainelConectados.collectAsState()
            val membrosConectados by com.nandohypesoft.comav.util.SessaoManager.membrosConectados.collectAsState()
            val membrosOnline = remember(membrosConectados) { membrosConectados.filter { it.status == "ONLINE" } }

            if (podeAcessarAdmin && mostrarPainelConectados) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = if (membrosOnline.isNotEmpty()) androidx.compose.ui.graphics.Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(8.dp)
                                ) {}
                                Text(
                                    text = "Membros Conectados (${membrosOnline.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }

                            TextButton(
                                onClick = { viewModel.alterarMostrarPainelConectados(false) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text("👁️ Ocultar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                        if (membrosOnline.isEmpty()) {
                            Text(
                                text = "Nenhum membro conectado no momento.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else {
                            membrosOnline.forEach { membro ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text("🟢", fontSize = 12.sp)
                                            Column {
                                                Text(
                                                    text = membro.nomeUsuario,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = membro.funcao,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (membro.horarioInicio.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "Desde ${membro.horarioInicio}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val formatoData = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
            val formatoDisplay = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
            val hojeStr = remember { formatoData.format(Date()) }
            val hojeDate = remember { formatoData.parse(hojeStr) ?: Date() }

            // 1. Botões Quadrados (Lista de Letras e Lista de Cifras)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    onClick = { viewModel.navegarPara(TelaDestino.LISTA_LETRAS) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🎵", fontSize = 28.sp)
                            Text("Lista de Letras", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }

                if (podeVerCifras) {
                    Card(
                        onClick = { viewModel.navegarPara(TelaDestino.LISTA_CIFRAS) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🎸", fontSize = 28.sp)
                                Text("Lista de Cifras", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }

            // 2. Card Editável de Preenchimento para o Ministro Escalado (Abaixo das listas de letras e cifras)
            val escalaMinistroAtiva = escalas.find { escala ->
                val ehMinistroEscalado = escala.nomeMinistro.equals(nomeUsuario.trim(), ignoreCase = true) || podeAcessarAdmin
                if (!ehMinistroEscalado) return@find false

                try {
                    val cultoDate = formatoData.parse(escala.dataCulto) ?: return@find false
                    val diffMillis = cultoDate.time - hojeDate.time
                    val diffDays = diffMillis / (1000 * 60 * 60 * 24)
                    // Disponível a partir do domingo anterior (até 7 dias antes do culto)
                    diffDays in 0..7 && escala.statusPreenchimento == "PENDENTE_PREENCHIMENTO"
                } catch (_: Exception) {
                    false
                }
            }

            if (escalaMinistroAtiva != null) {
                val dataExibicaoAtiva = try {
                    val d = formatoData.parse(escalaMinistroAtiva.dataCulto)
                    if (d != null) formatoDisplay.format(d) else escalaMinistroAtiva.dataCulto
                } catch (_: Exception) {
                    escalaMinistroAtiva.dataCulto
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🎼 Preencher Repertório",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "⏳ PENDENTE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.abrirEdicaoCulto(escalaMinistroAtiva)
                                viewModel.navegarPara(TelaDestino.CADASTRO_CULTO)
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Cadastrar Culto — ${escalaMinistroAtiva.diaSemana} ($dataExibicaoAtiva)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }



            // 3. Estatísticas de Uso (Oculto até ser habilitado no Painel Administrativo)
            if (mostrarEstatisticas) {
                Button(
                    onClick = { viewModel.navegarPara(TelaDestino.ESTATISTICAS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text("📊 Estatísticas de Uso", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // --- SEÇÃO DE ENSAIOS DA EQUIPE ---
            val ensaiosAtivos = ensaios.filter { it.dataEnsaio >= hojeStr }
            if (ensaiosAtivos.isNotEmpty()) {
                Text(
                    text = "🎸 Ensaio da Equipe",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                ensaiosAtivos.forEach { ensaio ->
                    val dataExibicao = try {
                        val d = formatoData.parse(ensaio.dataEnsaio)
                        if (d != null) formatoDisplay.format(d) else ensaio.dataEnsaio
                    } catch (_: Exception) {
                        ensaio.dataEnsaio
                    }

                    val ehCancelado = ensaio.status == "CANCELADO"

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (ehCancelado) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                enabled = podeAcessarAdmin,
                                onClick = {},
                                onLongClick = {
                                    if (podeAcessarAdmin) {
                                        ensaioParaExcluir = ensaio
                                    }
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ehCancelado) "❌ ENSAIO CANCELADO" else "📅 Próximo Ensaio",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (ehCancelado) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${ensaio.diaSemana} — $dataExibicao",
                                        fontSize = 13.sp,
                                        color = if (ehCancelado) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (ensaio.status) {
                                        "CANCELADO" -> MaterialTheme.colorScheme.error
                                        "CONFIRMADO" -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    }
                                ) {
                                    Text(
                                        text = when (ensaio.status) {
                                            "CANCELADO" -> "CANCELADO"
                                            "CONFIRMADO" -> "✓ CONFIRMADO"
                                            else -> "AGENDADO"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when (ensaio.status) {
                                            "CANCELADO" -> MaterialTheme.colorScheme.onError
                                            "CONFIRMADO" -> MaterialTheme.colorScheme.onPrimary
                                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (ehCancelado) {
                                Text(
                                    text = "⚠️ ATENÇÃO: O ensaio previsto para esta data foi CANCELADO pela liderança.",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }

                            // Miniaturas dos Vídeos do YouTube
                            val thumb1 = remember(ensaio.linkYoutube1) { YouTubeUtil.obterUrlThumbnail(ensaio.linkYoutube1) }
                            val thumb2 = remember(ensaio.linkYoutube2) { YouTubeUtil.obterUrlThumbnail(ensaio.linkYoutube2) }

                            if (thumb1 != null || thumb2 != null) {
                                Text(
                                    text = "Louvores para Estudo / Ensaio:",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (ehCancelado) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (thumb1 != null) {
                                        Card(
                                            shape = RoundedCornerShape(10.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { YouTubeUtil.abrirVideo(context, ensaio.linkYoutube1) }
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(95.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    AsyncImage(
                                                        model = thumb1,
                                                        contentDescription = "Vídeo 1",
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    Text("▶", fontSize = 28.sp, color = androidx.compose.ui.graphics.Color.White)
                                                }
                                                Text(
                                                    text = "Assistir Vídeo 1 ↗",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (thumb2 != null) {
                                        Card(
                                            shape = RoundedCornerShape(10.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { YouTubeUtil.abrirVideo(context, ensaio.linkYoutube2) }
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(95.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    AsyncImage(
                                                        model = thumb2,
                                                        contentDescription = "Vídeo 2",
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    Text("▶", fontSize = 28.sp, color = androidx.compose.ui.graphics.Color.White)
                                                }
                                                Text(
                                                    text = "Assistir Vídeo 2 ↗",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Ações do Administrador
                            if (podeAcessarAdmin) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (ensaio.status != "CONFIRMADO") {
                                        TextButton(onClick = { viewModel.confirmarEnsaio(ensaio.id) }) {
                                            Text(
                                                text = "✅ Confirmar Ensaio",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    if (!ehCancelado) {
                                        TextButton(onClick = { viewModel.cancelarEnsaio(ensaio, context) }) {
                                            Text(
                                                text = "❌ Cancelar Ensaio",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
                text = "Cultos e Escalas Agendadas",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            val escalasAtivas = escalas.filter { escala ->
                val estaPreenchido = escala.statusPreenchimento == "PREENCHIDO" || escala.itens.isNotEmpty()
                if (!estaPreenchido) return@filter false

                val nomeLimpo = nomeUsuario.trim().uppercase()
                val ehMinistro = escala.nomeMinistro.trim().uppercase() == nomeLimpo
                val ehVocal = escala.vocal1.trim().uppercase() == nomeLimpo ||
                              escala.vocal2.trim().uppercase() == nomeLimpo ||
                              escala.vocal3.trim().uppercase() == nomeLimpo ||
                              (escala.vocais.isNotBlank() && escala.vocais.uppercase().contains(nomeLimpo))
                val ehMusico = escala.tecladista.trim().uppercase() == nomeLimpo ||
                               escala.violonista.trim().uppercase() == nomeLimpo ||
                               escala.baterista.trim().uppercase() == nomeLimpo ||
                               escala.baixista.trim().uppercase() == nomeLimpo

                val ehMembroEnvolvido = ehMinistro || ehVocal || ehMusico || podeAcessarAdmin

                escala.dataCulto >= hojeStr && ehMembroEnvolvido
            }

            if (escalasAtivas.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Nenhum culto agendado no momento.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                escalasAtivas.forEach { escala ->
                    var expandido by remember(escala.id) { mutableStateOf(false) }

                    // Converter data yyyy-MM-dd para dd/MM/yyyy
                    val dataExibicao = try {
                        val d = formatoData.parse(escala.dataCulto)
                        if (d != null) formatoDisplay.format(d) else escala.dataCulto
                    } catch (_: Exception) {
                        escala.dataCulto
                    }

                    val cultoDate = try { formatoData.parse(escala.dataCulto) } catch (_: Exception) { null }
                    val diffDays = if (cultoDate != null) (cultoDate.time - hojeDate.time) / (1000 * 60 * 60 * 24) else 0L
                    val ehDonoOuAdmin = podeAcessarAdmin || escala.nomeMinistro.equals(nomeUsuario.trim(), ignoreCase = true)
                    val podeEditar = diffDays >= 1 && ehDonoOuAdmin // Visível até 1 dia antes e apenas para o criador ou admin

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandido = !expandido }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Ministro: ${escala.nomeMinistro}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Text(
                                        text = "Culto: ${escala.diaSemana} — $dataExibicao",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                TextButton(onClick = { expandido = !expandido }) {
                                    Text(
                                        text = if (expandido) "Recolher" else "Expandir",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            if (expandido) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                if (escala.vocais.isNotBlank()) {
                                    Text("🎤 Vocais: ${escala.vocais}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                }

                                val temMusicos = escala.tecladista.isNotBlank() || escala.violonista.isNotBlank() || escala.baterista.isNotBlank() || escala.baixista.isNotBlank()
                                if (temMusicos) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("🎸 Músicos Escalados:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (escala.tecladista.isNotBlank()) Text("  • Teclado: ${escala.tecladista}", fontSize = 12.sp)
                                        if (escala.violonista.isNotBlank()) Text("  • Violão: ${escala.violonista}", fontSize = 12.sp)
                                        if (escala.baterista.isNotBlank()) Text("  • Bateria: ${escala.baterista}", fontSize = 12.sp)
                                        if (escala.baixista.isNotBlank()) Text("  • Baixo: ${escala.baixista}", fontSize = 12.sp)
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                Text("Repertório:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                if (escala.itens.isEmpty()) {
                                    Text(
                                        text = "⏳ Louvores ainda não cadastrados pela ministra/ministro.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val todasMusicas = viewModel.todasMusicas.collectAsState().value
                                    val playlistDoCulto = remember(escala.itens, todasMusicas) {
                                        escala.itens.mapNotNull { item ->
                                            todasMusicas.find { m -> (item.identificadorMusica > 0 && m.identificador == item.identificadorMusica) || m.titulo.equals(item.tituloMusica, ignoreCase = true) }
                                        }
                                    }

                                    escala.itens.forEachIndexed { idx, item ->
                                        val extraTag = if (item.ehExtra) " [Extra]" else ""
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val musicaEncontrada = todasMusicas.find { m -> (item.identificadorMusica > 0 && m.identificador == item.identificadorMusica) || m.titulo.equals(item.tituloMusica, ignoreCase = true) }
                                                    if (musicaEncontrada != null) {
                                                        viewModel.abrirVisualizador(musicaEncontrada, playlistDoCulto)
                                                    } else {
                                                        viewModel.atualizarConsulta(item.tituloMusica)
                                                        if (tipoFuncaoEquipe == TipoFuncaoEquipe.MUSICO) {
                                                            viewModel.navegarPara(TelaDestino.LISTA_CIFRAS)
                                                        } else {
                                                            viewModel.navegarPara(TelaDestino.LISTA_LETRAS)
                                                        }
                                                    }
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("${idx + 1}.", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    if (item.identificadorMusica > 0) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = MaterialTheme.colorScheme.primaryContainer
                                                        ) {
                                                            Text(
                                                                text = "Nº ${item.identificadorMusica}",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "${item.tituloMusica} ${if (item.cantor.isNotBlank()) "— ${item.cantor}" else ""}$extraTag",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = if (tipoFuncaoEquipe == TipoFuncaoEquipe.MUSICO) "🎸 Cifra ↗" else "🎤 Letra ↗",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { escalaParaDetalhes = escala }) {
                                        Text(
                                            text = "ℹ️ detalhes da equipe",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.sp
                                        )
                                    }

                                    if (podeEditar) {
                                        TextButton(onClick = { viewModel.abrirEdicaoCulto(escala) }) {
                                            Text("Editar", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
