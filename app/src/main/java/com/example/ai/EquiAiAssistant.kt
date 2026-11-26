package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReceiptAnalysisResult(
    val entryType: String,
    val category: String,
    val description: String,
    val totalAmount: Double,
    val supplier: String,
    val invoiceNumber: String,
    val receiptDateIso: String = "",
    val itemName: String,
    val quantity: Double,
    val unit: String,
    val batchNumber: String,
    val suggestedHorseName: String,
    val summary: String
)

enum class ParsedFieldActionKind {
    HEALTH_RECORD,
    FEED_EXTRA,
    FINANCIAL_ENTRY,
    MAINTENANCE,
    INCIDENT
}

data class ParsedFieldAction(
    val kind: ParsedFieldActionKind,
    val horseName: String,
    val title: String,
    val detail: String,
    val amount: Double,
    val quantity: Double,
    val unit: String,
    val feedItemName: String,
    val category: String
)

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class ReceiptSuccess(val result: ReceiptAnalysisResult) : AiTaskState
    data class CommandSuccess(val actions: List<ParsedFieldAction>) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

object EquiAiAssistant {
    private const val TAG = "EquiAiAssistant"
    private const val AI_TIMEOUT_MS = 45_000L

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "entryType" to Schema.enumeration(listOf("DESPESA", "RECEITA"), "Tipo financeiro"),
            "category" to Schema.enumeration(
                listOf("RACAO", "VETERINARIO", "FERRAGEAMENTO", "SUPLEMENTOS", "PROVA_FRETE", "MANUTENCAO", "PENSAO", "OUTROS"),
                "Categoria do gasto ou receita"
            ),
            "description" to Schema.string("Descrição resumida da nota ou recibo"),
            "totalAmount" to Schema.double("Valor total em reais (ex: 1200.50)"),
            "supplier" to Schema.string("Nome do fornecedor, agropecuária ou profissional", nullable = true),
            "invoiceNumber" to Schema.string("Número da nota fiscal ou recibo", nullable = true),
            "receiptDateIso" to Schema.string("Data da emissão da nota fiscal ou recibo no formato YYYY-MM-DD, se visível", nullable = true),
            "itemName" to Schema.string("Nome principal do insumo/ração/medicamento comprado, se houver", nullable = true),
            "quantity" to Schema.double("Quantidade total comprada (em kg, unidades ou doses)", nullable = true),
            "unit" to Schema.string("Unidade (kg, saco, fardo, dose, un)", nullable = true),
            "batchNumber" to Schema.string("Número do lote se visível", nullable = true),
            "suggestedHorseName" to Schema.string("Nome do cavalo citado no recibo, se houver", nullable = true),
            "summary" to Schema.string("Resumo claro de 1 frase do que foi identificado")
        ),
        optionalProperties = listOf("supplier", "invoiceNumber", "receiptDateIso", "itemName", "quantity", "unit", "batchNumber", "suggestedHorseName")
    )

    private val receiptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
            }
        )
    }

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "actions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "kind" to Schema.enumeration(
                            listOf("HEALTH_RECORD", "FEED_EXTRA", "FINANCIAL_ENTRY", "MAINTENANCE", "INCIDENT"),
                            "Tipo de ação identificada"
                        ),
                        "horseName" to Schema.string("Nome do cavalo correspondente ou vazio se geral"),
                        "title" to Schema.string("Título curto do registro"),
                        "detail" to Schema.string("Observação, produto, dosagem ou detalhes"),
                        "amount" to Schema.double("Valor em R$ se mencionado, senão 0"),
                        "quantity" to Schema.double("Quantidade de ração/suplemento se mencionado, senão 0"),
                        "unit" to Schema.string("Unidade (kg, fardo, dose, un)"),
                        "feedItemName" to Schema.string("Nome do insumo de estoque correspondente ou vazio"),
                        "category" to Schema.string("Subcategoria: VACINA/VERMIFUGO/EXAME_AIE/FERRAGEAMENTO ou RACAO/VETERINARIO/MANUTENCAO/CERCA/BEBEDOURO/BAIA/OUTROS")
                    )
                ),
                description = "Lista de ações extraídas do relato do usuário"
            )
        )
    )

    private val commandModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
            }
        )
    }

    suspend fun analyzeReceiptImage(
        bitmap: Bitmap,
        horseNames: List<String>,
        feedNames: List<String>
    ): ReceiptAnalysisResult {
        val scaled = scaleBitmapSafely(bitmap, maxSide = 1400)
        val prompt = buildString {
            appendLine("Você é um assistente especialista em gestão de haras e agropecuária.")
            appendLine("Analise a imagem desta nota fiscal, cupom fiscal ou recibo (ração, medicamento, veterinário, ferrador ou manutenção).")
            appendLine("Extraia o valor total, o fornecedor, a data de emissão (formato YYYY-MM-DD), número da nota e insumos reais visíveis na imagem sem inventar números.")
            if (horseNames.isNotEmpty()) {
                appendLine("Cavalos cadastrados no haras: ${horseNames.joinToString(", ")}.")
            }
            if (feedNames.isNotEmpty()) {
                appendLine("Insumos já cadastrados no estoque: ${feedNames.joinToString(", ")}.")
            }
        }
        try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                receiptModel.generateContent(
                    content {
                        image(scaled)
                        text(prompt)
                    }
                )
            }
            val jsonText = response.text ?: throw IllegalStateException("A IA não retornou dados da imagem.")
            val json = JSONObject(jsonText)
            return ReceiptAnalysisResult(
                entryType = json.safeString("entryType", "DESPESA"),
                category = json.safeString("category", "OUTROS"),
                description = json.safeString("description", "Compra / Recibo"),
                totalAmount = json.safeDouble("totalAmount", 0.0).coerceAtLeast(0.0),
                supplier = json.safeString("supplier", ""),
                invoiceNumber = json.safeString("invoiceNumber", ""),
                receiptDateIso = normalizeIsoDate(json.safeString("receiptDateIso", "")),
                itemName = json.safeString("itemName", ""),
                quantity = json.safeDouble("quantity", 0.0).coerceAtLeast(0.0),
                unit = json.safeString("unit", "kg").ifBlank { "kg" },
                batchNumber = json.safeString("batchNumber", ""),
                suggestedHorseName = json.safeString("suggestedHorseName", ""),
                summary = json.safeString("summary", "Nota analisada com sucesso.")
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt analysis timed out", e)
            throw IllegalStateException("A leitura da nota demorou mais que o esperado. Tente novamente.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt analysis failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Falha ao analisar foto da nota fiscal.")
        }
    }

    suspend fun parseNaturalFieldCommand(
        commandText: String,
        horseNames: List<String>,
        feedNames: List<String>
    ): List<ParsedFieldAction> {
        val prompt = buildString {
            appendLine("Você é um assistente de campo de um haras (EquiGestão Pro).")
            appendLine("Converta a frase ou áudio transcrito do usuário em ações estruturadas.")
            appendLine("Cavalos do plantel: ${horseNames.joinToString(", ").ifBlank { "Nenhum informado" }}.")
            appendLine("Insumos no estoque: ${feedNames.joinToString(", ").ifBlank { "Nenhum informado" }}.")
            appendLine("Regras:")
            appendLine("- Se mencionar vacina, vermífugo, exame AIE/Mormo ou ferrageamento -> HEALTH_RECORD.")
            appendLine("- Se mencionar dar ração/feno/suplemento extra ou trato -> FEED_EXTRA.")
            appendLine("- Se mencionar pagamento, compra, gasto ou recebimento -> FINANCIAL_ENTRY.")
            appendLine("- Se mencionar cerca quebrada, bebedouro, baia para consertar, pista -> MAINTENANCE.")
            appendLine("- Se mencionar manqueira, cólica, ferimento ou observação clínica -> INCIDENT.")
            appendLine("- Se citar múltiplos cavalos na mesma ação (ex: Trovão e Relâmpago), gere 1 item para cada cavalo.")
            appendLine()
            appendLine("Texto do usuário: \"$commandText\"")
        }

        try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                commandModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("Resposta vazia da IA.")
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("actions") ?: return emptyList()
            val list = mutableListOf<ParsedFieldAction>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val kind = runCatching {
                    ParsedFieldActionKind.valueOf(obj.safeString("kind", "INCIDENT"))
                }.getOrDefault(ParsedFieldActionKind.INCIDENT)
                list += ParsedFieldAction(
                    kind = kind,
                    horseName = obj.safeString("horseName", ""),
                    title = obj.safeString("title", "Registro de Campo"),
                    detail = obj.safeString("detail", ""),
                    amount = obj.safeDouble("amount", 0.0).coerceAtLeast(0.0),
                    quantity = obj.safeDouble("quantity", 0.0).coerceAtLeast(0.0),
                    unit = obj.safeString("unit", "kg").ifBlank { "kg" },
                    feedItemName = obj.safeString("feedItemName", ""),
                    category = obj.safeString("category", "OUTROS")
                )
            }
            return list
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Command parsing timed out", e)
            throw IllegalStateException("Tempo esgotado ao interpretar comando. Tente novamente.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Command parsing failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Não foi possível interpretar o lançamento.")
        }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxSide && h <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun JSONObject.safeString(key: String, default: String = ""): String =
        if (isNull(key)) default else optString(key, default).takeUnless { it.equals("null", ignoreCase = true) } ?: default

    private fun JSONObject.safeDouble(key: String, default: Double = 0.0): Double {
        if (isNull(key)) return default
        val value = optDouble(key, default)
        return if (value.isNaN() || value.isInfinite()) default else value
    }

    fun normalizeIsoDate(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return cleaned
        val brMatch = Regex("^(\\d{2})/(\\d{2})/(\\d{4})$").find(cleaned)
        if (brMatch != null) {
            val (dd, mm, yyyy) = brMatch.destructured
            return "$yyyy-$mm-$dd"
        }
        return ""
    }

    fun todayIsoDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun parseIsoDateToMillis(iso: String): Long? {
        val normalized = normalizeIsoDate(iso)
        if (normalized.isBlank()) return null
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            fmt.parse(normalized)?.time
        }.getOrNull()
    }
}
