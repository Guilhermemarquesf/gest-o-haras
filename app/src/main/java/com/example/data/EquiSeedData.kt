package com.example.data

import com.example.model.*
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object EquiSeedData {
    suspend fun seedRealisticHaras(
        db: FirebaseFirestore,
        orgId: String,
        ownerId: String,
        memberUids: List<String>,
        financeViewerUids: List<String>
    ) {
        val orgRef = db.collection(EquiRepository.COL_ORGANIZACOES).document(orgId)
        val batch = db.batch()
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        // Clients (CTE / Pensão)
        val client1Ref = orgRef.collection(EquiRepository.COL_CLIENTES_PENSAO).document("cli_carlos_eduardo")
        val client2Ref = orgRef.collection(EquiRepository.COL_CLIENTES_PENSAO).document("cli_marina_alves")
        val clients = listOf(
            client1Ref to BoardingClient(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                name = "Carlos Eduardo Rezende", phone = "(31) 99841-2210", email = "carlos.rezende@fazendaitatiaia.com.br",
                monthlyBoardingFee = 1850.0, monthlyTrainingFee = 1200.0, dueDay = 10L, active = true,
                notes = "Pensão completa + treinamento de marcha batida"
            ),
            client2Ref to BoardingClient(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                name = "Marina Alves Monteiro", phone = "(19) 99122-4490", email = "marina@harasmonteiro.com.br",
                monthlyBoardingFee = 1750.0, monthlyTrainingFee = 950.0, dueDay = 15L, active = true,
                notes = "Égua em preparação para copa de marcha"
            )
        )
        clients.forEach { (ref, item) -> batch.set(ref, item.toCreateMap()) }

        // Cavalos
        val h1Ref = orgRef.collection(EquiRepository.COL_CAVALOS).document("horse_imperador")
        val h2Ref = orgRef.collection(EquiRepository.COL_CAVALOS).document("horse_aurora")
        val h3Ref = orgRef.collection(EquiRepository.COL_CAVALOS).document("horse_trovoada")
        val h4Ref = orgRef.collection(EquiRepository.COL_CAVALOS).document("horse_relampago")
        val h5Ref = orgRef.collection(EquiRepository.COL_CAVALOS).document("horse_estrela")

        val horses = listOf(
            h1Ref to Horse(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Imperador da Serra", registrationNumber = "ABCCMM-142580", microchip = "985112004829104",
                coat = "Castanha", sex = HorseSex.GARANHAO.name, birthDate = "2019-09-14",
                breed = "Mangalarga Marchador", category = HorseCategory.REPRODUTOR.name,
                location = "Baia 01 - Pavilhão A", status = HorseStatus.ATIVO.name,
                sireName = "Favacho Estanho", damName = "Serra Dourada",
                paternalGrandsire = "Favacho Único", paternalGranddam = "Favacho Flor",
                maternalGrandsire = "Herdade Capricho", maternalGranddam = "Serra Branca",
                notes = "Reprodutor chefe do haras, marcha picada de elite."
            ),
            h2Ref to Horse(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Aurora do Lago", registrationNumber = "ABCCMM-168921", microchip = "985112004829331",
                coat = "Alazã", sex = HorseSex.EGUA.name, birthDate = "2020-11-02",
                breed = "Mangalarga Marchador", category = HorseCategory.MATRIZ.name,
                location = "Piquete Maternidade 02", status = HorseStatus.ATIVO.name,
                sireName = "Traituba Aviso", damName = "Lagoa Azul",
                paternalGrandsire = "Traituba Jambo", paternalGranddam = "Traituba Rainha",
                maternalGrandsire = "Ouro Fino", maternalGranddam = "Estrela Guia",
                notes = "Matriz doadora de embriões, prenha de 7 meses."
            ),
            h3Ref to Horse(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Trovoada King", registrationNumber = "ABQM-P291044", microchip = "985112005110922",
                coat = "Zaina", sex = HorseSex.CASTRADO.name, birthDate = "2021-04-18",
                breed = "Quarto de Milha", category = HorseCategory.PENSIONISTA.name,
                location = "Baia 04 - Pavilhão B", status = HorseStatus.ATIVO.name,
                sireName = "El Shady Zorrero", damName = "Miss Trouble Dual",
                paternalGrandsire = "Shady Leo", paternalGranddam = "Elisa Zorrero",
                maternalGrandsire = "Smokin Duehickey", maternalGranddam = "Miss Peppy",
                clientId = client1Ref.id, clientName = "Carlos Eduardo Rezende",
                notes = "Atleta de Três Tambores em campanha regional."
            ),
            h4Ref to Horse(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Relâmpago Dourado", registrationNumber = "ABCCMM-181209", microchip = "985112005440811",
                coat = "Tordilha", sex = HorseSex.CASTRADO.name, birthDate = "2022-01-25",
                breed = "Mangalarga Marchador", category = HorseCategory.PENSIONISTA.name,
                location = "Baia 06 - Pavilhão B", status = HorseStatus.TRATAMENTO.name,
                sireName = "Imperador da Serra", damName = "Brisa da Mata",
                paternalGrandsire = "Favacho Estanho", paternalGranddam = "Serra Dourada",
                maternalGrandsire = "Caxambu Beijo", maternalGranddam = "Brisa Leve",
                clientId = client2Ref.id, clientName = "Marina Alves Monteiro",
                notes = "Em recuperação leve pós-casqueamento corretivo."
            ),
            h5Ref to Horse(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Estrela da Manhã", registrationNumber = "ABCCMM-204910", microchip = "985112006001245",
                coat = "Pampa de Preto", sex = HorseSex.EGUA.name, birthDate = "2024-08-10",
                breed = "Mangalarga Marchador", category = HorseCategory.POTRO.name,
                location = "Pasto das Potras", status = HorseStatus.ATIVO.name,
                sireName = "Imperador da Serra", damName = "Aurora do Lago",
                paternalGrandsire = "Favacho Estanho", paternalGranddam = "Serra Dourada",
                maternalGrandsire = "Traituba Aviso", maternalGranddam = "Lagoa Azul",
                notes = "Potra em iniciação de cabresto e redondel."
            )
        )
        horses.forEach { (ref, h) -> batch.set(ref, h.toCreateMap()) }

        // Estoque de Insumos
        val f1Ref = orgRef.collection(EquiRepository.COL_ESTOQUE_INSUMOS).document("feed_racao_atleta")
        val f2Ref = orgRef.collection(EquiRepository.COL_ESTOQUE_INSUMOS).document("feed_racao_potro")
        val f3Ref = orgRef.collection(EquiRepository.COL_ESTOQUE_INSUMOS).document("feed_feno_coast")
        val f4Ref = orgRef.collection(EquiRepository.COL_ESTOQUE_INSUMOS).document("feed_suplemento_min")
        val f5Ref = orgRef.collection(EquiRepository.COL_ESTOQUE_INSUMOS).document("feed_maravalha")

        val feedItems = listOf(
            f1Ref to FeedItem(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Ração Performance 14% PB", category = FeedCategory.RACAO.name,
                subType = "Atleta", unit = "kg", stockQty = 420.0, minStockQty = 200.0,
                avgUnitPrice = 3.85, lastSupplier = "AgroNutri Minas", lastInvoice = "NF-8841",
                batchNumber = "LOT-26A14", expiryDateMillis = now + 95 * dayMs
            ),
            f2Ref to FeedItem(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Ração Potros Crescimento 18%", category = FeedCategory.RACAO.name,
                subType = "Potro / Reprodução", unit = "kg", stockQty = 65.0, minStockQty = 120.0,
                avgUnitPrice = 4.40, lastSupplier = "AgroNutri Minas", lastInvoice = "NF-8841",
                batchNumber = "LOT-26P18", expiryDateMillis = now + 18 * dayMs
            ),
            f3Ref to FeedItem(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Feno Tifton 85 Premium", category = FeedCategory.FENO.name,
                subType = "Volumoso", unit = "fardo", stockQty = 48.0, minStockQty = 25.0,
                avgUnitPrice = 32.0, lastSupplier = "Fazenda São José", lastInvoice = "NF-319",
                batchNumber = "CORTE-MAR26", expiryDateMillis = now + 180 * dayMs
            ),
            f4Ref to FeedItem(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Suplemento Organnact Articular", category = FeedCategory.SUPLEMENTO.name,
                subType = "Mineral / Vitamínico", unit = "dose", stockQty = 18.0, minStockQty = 30.0,
                avgUnitPrice = 8.90, lastSupplier = "VetShop Rural", lastInvoice = "NF-1204",
                batchNumber = "ORG-772B", expiryDateMillis = now + 12 * dayMs
            ),
            f5Ref to FeedItem(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                name = "Maravalha Prensada Cocheira", category = FeedCategory.COCHEIRA.name,
                subType = "Cama", unit = "fardo", stockQty = 35.0, minStockQty = 15.0,
                avgUnitPrice = 24.50, lastSupplier = "Madeireira Vale", lastInvoice = "NF-552",
                batchNumber = "MV-2026-03"
            )
        )
        feedItems.forEach { (ref, item) -> batch.set(ref, item.toCreateMap()) }

        // Dietas
        val diets = listOf(
            DietPlan(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h1Ref.id, horseName = "Imperador da Serra",
                feedItemId = f1Ref.id, feedItemName = "Ração Performance 14% PB",
                unit = "kg", morningQty = 2.5, afternoonQty = 1.5, nightQty = 2.5, active = true
            ),
            DietPlan(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h3Ref.id, horseName = "Trovoada King",
                feedItemId = f1Ref.id, feedItemName = "Ração Performance 14% PB",
                unit = "kg", morningQty = 2.0, afternoonQty = 2.0, nightQty = 2.0, active = true
            ),
            DietPlan(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h4Ref.id, horseName = "Relâmpago Dourado",
                feedItemId = f4Ref.id, feedItemName = "Suplemento Organnact Articular",
                unit = "dose", morningQty = 1.0, afternoonQty = 0.0, nightQty = 1.0, active = true
            ),
            DietPlan(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h5Ref.id, horseName = "Estrela da Manhã",
                feedItemId = f2Ref.id, feedItemName = "Ração Potros Crescimento 18%",
                unit = "kg", morningQty = 1.5, afternoonQty = 1.0, nightQty = 1.5, active = true
            )
        )
        diets.forEach { d -> batch.set(orgRef.collection(EquiRepository.COL_DIETAS).document(), d.toCreateMap()) }

        // Registros de Saúde
        val healthRecords = listOf(
            HealthRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h3Ref.id, horseName = "Trovoada King",
                recordType = HealthRecordType.EXAME_AIE.name,
                title = "Exame AIE + Mormo (GTA)", productOrDetail = "Coleta Laboratorial Oficial",
                batch = "LAB-2026-991", dose = "Sangue", professional = "Dr. Rodrigo Peixoto",
                appliedDateMillis = now - 54 * dayMs, nextDueDateMillis = now + 6 * dayMs,
                cost = 320.0, completed = true, notes = "Vencendo em 6 dias — renovar antes da prova!"
            ),
            HealthRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h1Ref.id, horseName = "Imperador da Serra",
                recordType = HealthRecordType.EXAME_MORMO.name,
                title = "Exame Mormo (GTA)", productOrDetail = "Soro-aglutinação MAPA",
                batch = "LAB-2026-710", dose = "Soro", professional = "Dr. Rodrigo Peixoto",
                appliedDateMillis = now - 63 * dayMs, nextDueDateMillis = now - 3 * dayMs,
                cost = 190.0, completed = true, notes = "VENCIDO há 3 dias — agendar coleta urgente."
            ),
            HealthRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h2Ref.id, horseName = "Aurora do Lago",
                recordType = HealthRecordType.VACINA.name,
                title = "Vacina Encefalomielite + Tétano", productOrDetail = "Tri-Equi",
                batch = "LT-4410B", batchExpiryMillis = now + 150 * dayMs,
                invoiceRef = "NF-1198", supplier = "VetShop Rural",
                dose = "2 ml IM", professional = "Dra. Camila Borges",
                appliedDateMillis = now - 355 * dayMs, nextDueDateMillis = now + 10 * dayMs,
                cost = 145.0, completed = true, notes = "Reforço anual próximo."
            ),
            HealthRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h4Ref.id, horseName = "Relâmpago Dourado",
                recordType = HealthRecordType.FERRAGEAMENTO.name,
                title = "Ferrageamento Corretivo Anterior", productOrDetail = "Ferradura alumínio leve c/ palmilha",
                batch = "N/A", dose = "4 cascos", professional = "Ferrador Marcos Silva",
                appliedDateMillis = now - 33 * dayMs, nextDueDateMillis = now + 2 * dayMs,
                cost = 380.0, completed = true, notes = "Ciclo 35 dias — aprumo evoluindo bem."
            ),
            HealthRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h5Ref.id, horseName = "Estrela da Manhã",
                recordType = HealthRecordType.VERMIFUGO.name,
                title = "Vermifugação Pasta Oral", productOrDetail = "Ivermectina + Praziquantel",
                batch = "VM-881", batchExpiryMillis = now + 240 * dayMs,
                invoiceRef = "NF-1204", supplier = "VetShop Rural",
                dose = "350 kg", professional = "Dra. Camila Borges",
                appliedDateMillis = now - 20 * dayMs, nextDueDateMillis = now + 70 * dayMs,
                cost = 78.0, completed = true, notes = "Controle parasitário trimestral."
            )
        )
        healthRecords.forEach { hr -> batch.set(orgRef.collection(EquiRepository.COL_REGISTROS_SAUDE).document(), hr.toCreateMap()) }

        // Movimentações Financeiras (6 meses)
        val fmtMonth = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        val monthOffsets = (5 downTo 0).toList()
        val historicalTotals = listOf(8400.0, 9150.0, 8750.0, 10200.0, 9600.0, 11450.0)

        monthOffsets.forEachIndexed { idx, monthsAgo ->
            cal.timeInMillis = now
            cal.add(Calendar.MONTH, -monthsAgo)
            val mKey = fmtMonth.format(cal.time)
            val mDate = cal.timeInMillis

            if (monthsAgo > 0) {
                val histRacao = FinancialEntry(
                    orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.RACAO.name,
                    description = "Ração e Volumoso ($mKey)", totalAmount = historicalTotals[idx] * 0.45,
                    status = FinancialStatus.PAGO.name, paymentMethod = "PIX",
                    allocationType = AllocationType.GRUPO_CAVALOS.name,
                    horseIds = listOf(h1Ref.id, h2Ref.id, h3Ref.id, h4Ref.id, h5Ref.id),
                    horseNamesSummary = "Todo o Plantel (5 animais)",
                    monthKey = mKey, dateMillis = mDate, notes = "Histórico mensal consolidado"
                )
                val histVet = FinancialEntry(
                    orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.VETERINARIO.name,
                    description = "Assistência Veterinária ($mKey)", totalAmount = historicalTotals[idx] * 0.25,
                    status = FinancialStatus.PAGO.name, paymentMethod = "Transferência",
                    allocationType = AllocationType.GRUPO_CAVALOS.name,
                    horseIds = listOf(h1Ref.id, h2Ref.id, h3Ref.id),
                    horseNamesSummary = "Imperador, Aurora, Trovoada",
                    monthKey = mKey, dateMillis = mDate, notes = "Visitas e protocolos"
                )
                val histManut = FinancialEntry(
                    orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.MANUTENCAO.name,
                    description = "Folha e Manutenção Pista/Pastos ($mKey)", totalAmount = historicalTotals[idx] * 0.30,
                    status = FinancialStatus.PAGO.name, paymentMethod = "Boleto",
                    allocationType = AllocationType.CUSTO_GERAL.name,
                    horseIds = emptyList(), horseNamesSummary = "Custo Geral da Propriedade",
                    monthKey = mKey, dateMillis = mDate, notes = "Operação"
                )
                batch.set(orgRef.collection(EquiRepository.COL_MOVIMENTACOES_FINANCEIRAS).document(), histRacao.toCreateMap())
                batch.set(orgRef.collection(EquiRepository.COL_MOVIMENTACOES_FINANCEIRAS).document(), histVet.toCreateMap())
                batch.set(orgRef.collection(EquiRepository.COL_MOVIMENTACOES_FINANCEIRAS).document(), histManut.toCreateMap())
            } else {
                val currentEntries = listOf(
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.RACAO.name,
                        description = "Compra 20 sacos Ração Performance 14%", totalAmount = 2920.0,
                        status = FinancialStatus.PAGO.name, paymentMethod = "PIX",
                        allocationType = AllocationType.GRUPO_CAVALOS.name,
                        horseIds = listOf(h1Ref.id, h3Ref.id, h4Ref.id),
                        horseNamesSummary = "Imperador, Trovoada, Relâmpago",
                        monthKey = mKey, dateMillis = now - 5 * dayMs, notes = "NF 8841 - AgroNutri"
                    ),
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.FERRAGEAMENTO.name,
                        description = "Ferrageamento Corretivo - Relâmpago", totalAmount = 380.0,
                        status = FinancialStatus.PAGO.name, paymentMethod = "PIX",
                        allocationType = AllocationType.CAVALO_UNICO.name,
                        horseIds = listOf(h4Ref.id), horseNamesSummary = "Relâmpago Dourado",
                        clientId = client2Ref.id, clientName = "Marina Alves Monteiro",
                        monthKey = mKey, dateMillis = now - 3 * dayMs, notes = "Repassar na fatura mensal CTE"
                    ),
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.PROVA_FRETE.name,
                        description = "Inscrição + Frete Etapa Três Tambores", totalAmount = 1450.0,
                        status = FinancialStatus.PAGO.name, paymentMethod = "Cartão",
                        allocationType = AllocationType.CAVALO_UNICO.name,
                        horseIds = listOf(h3Ref.id), horseNamesSummary = "Trovoada King",
                        clientId = client1Ref.id, clientName = "Carlos Eduardo Rezende",
                        monthKey = mKey, dateMillis = now - 2 * dayMs, notes = "Etapa Regional Haras Boa Vista"
                    ),
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.VETERINARIO.name,
                        description = "Ultrassom Reprodutivo + Hormônio", totalAmount = 860.0,
                        status = FinancialStatus.PENDENTE.name, paymentMethod = "Boleto",
                        allocationType = AllocationType.CAVALO_UNICO.name,
                        horseIds = listOf(h2Ref.id), horseNamesSummary = "Aurora do Lago",
                        monthKey = mKey, dateMillis = now - dayMs, notes = "Acompanhamento gestacional"
                    ),
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.DESPESA.name, category = FinancialCategory.MANUTENCAO.name,
                        description = "Energia, Manutenção de Cercas e Equipe", totalAmount = 3400.0,
                        status = FinancialStatus.PAGO.name, paymentMethod = "Transferência",
                        allocationType = AllocationType.CUSTO_GERAL.name,
                        horseIds = emptyList(), horseNamesSummary = "Custo Geral da Propriedade",
                        monthKey = mKey, dateMillis = now - 4 * dayMs, notes = "Despesa fixa mensal"
                    ),
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.RECEITA.name, category = FinancialCategory.PENSAO.name,
                        description = "Mensalidade Pensão + Treino - Carlos Eduardo", totalAmount = 3050.0,
                        status = FinancialStatus.PAGO.name, paymentMethod = "PIX",
                        allocationType = AllocationType.CAVALO_UNICO.name,
                        horseIds = listOf(h3Ref.id), horseNamesSummary = "Trovoada King",
                        clientId = client1Ref.id, clientName = "Carlos Eduardo Rezende",
                        monthKey = mKey, dateMillis = now - 6 * dayMs, notes = "Mensalidade em dia"
                    ),
                    FinancialEntry(
                        orgId = orgId, ownerId = ownerId, memberUids = memberUids, financeViewerUids = financeViewerUids,
                        entryType = FinancialEntryType.RECEITA.name, category = FinancialCategory.PENSAO.name,
                        description = "Mensalidade Pensão + Treino - Marina Alves", totalAmount = 2700.0,
                        status = FinancialStatus.PENDENTE.name, paymentMethod = "Boleto",
                        allocationType = AllocationType.CAVALO_UNICO.name,
                        horseIds = listOf(h4Ref.id), horseNamesSummary = "Relâmpago Dourado",
                        clientId = client2Ref.id, clientName = "Marina Alves Monteiro",
                        monthKey = mKey, dateMillis = now - 1 * dayMs, notes = "Aguardando compensação"
                    )
                )
                currentEntries.forEach { fe ->
                    batch.set(orgRef.collection(EquiRepository.COL_MOVIMENTACOES_FINANCEIRAS).document(), fe.toCreateMap())
                }
            }
        }

        // Reprodução
        val repros = listOf(
            ReproductionRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                mareId = h2Ref.id, mareName = "Aurora do Lago", stallionName = "Imperador da Serra",
                eventType = ReproductionEventType.ULTRASSOM.name,
                eventDateMillis = now - 15 * dayMs, expectedFoalingMillis = now + 115 * dayMs,
                result = "Prenhez Confirmada (7 meses)", veterinarian = "Dra. Camila Borges",
                notes = "Batimento fetal normal, mantendo suplementação."
            ),
            ReproductionRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                mareId = h2Ref.id, mareName = "Aurora do Lago", stallionName = "Imperador da Serra",
                eventType = ReproductionEventType.TRANSFERENCIA_EMBRIAO.name,
                eventDateMillis = now - 210 * dayMs, expectedFoalingMillis = now + 125 * dayMs,
                result = "Embrião Viável Grau 1", veterinarian = "Dra. Camila Borges",
                notes = "Protocolo de estação de monta 2026."
            )
        )
        repros.forEach { rr -> batch.set(orgRef.collection(EquiRepository.COL_REPRODUCAO).document(), rr.toCreateMap()) }

        // Treinos & Competições
        val trainings = listOf(
            TrainingRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h3Ref.id, horseName = "Trovoada King",
                recordKind = TrainingKind.COMPETICAO.name, modality = "Três Tambores",
                intensity = "Intensa", durationMinutes = 35L,
                eventName = "Copa Regional Quarto de Milha", placement = "2º Lugar (17.14s)",
                prizeAmount = 4200.0, entryCost = 650.0, trainerName = "Lucas Andrade",
                dateMillis = now - 7 * dayMs, notes = "Excelente giro no 3º tambor."
            ),
            TrainingRecord(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h1Ref.id, horseName = "Imperador da Serra",
                recordKind = TrainingKind.TREINO.name, modality = "Pista",
                intensity = "Moderada", durationMinutes = 50L,
                eventName = "", placement = "", prizeAmount = 0.0, entryCost = 0.0,
                trainerName = "Lucas Andrade", dateMillis = now - dayMs,
                notes = "Diagramação de marcha picada e flexão cervical."
            )
        )
        trainings.forEach { tr -> batch.set(orgRef.collection(EquiRepository.COL_TREINOS).document(), tr.toCreateMap()) }

        // Ocorrências
        val incident = StableIncident(
            orgId = orgId, ownerId = ownerId, memberUids = memberUids,
            horseId = h4Ref.id, horseName = "Relâmpago Dourado",
            incidentType = IncidentType.OBSERVACAO.name,
            description = "Pequena sensibilidade no boleto anterior esquerdo após treino leve.",
            reportedBy = "José (Tratador)", resolved = false
        )
        batch.set(orgRef.collection(EquiRepository.COL_OCORRENCIAS).document(), incident.toCreateMap())

        // Histórico de Movimentação dos Animais
        val movements = listOf(
            HorseMovement(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h2Ref.id, horseName = "Aurora do Lago",
                movementType = HorseMovementType.BAIA_PIQUETE.name,
                fromLocation = "Baia 03 - Pavilhão A",
                toLocation = "Piquete Maternidade 02",
                statusLabel = HorseStatus.ATIVO.label,
                responsibleName = "Dra. Camila Borges",
                reason = "Transferida para piquete maternidade aos 7 meses de gestação",
                movementDateMillis = now - 12 * dayMs
            ),
            HorseMovement(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                horseId = h3Ref.id, horseName = "Trovoada King",
                movementType = HorseMovementType.ENTRADA.name,
                fromLocation = "Fazenda Itatiaia",
                toLocation = "Baia 04 - Pavilhão B",
                statusLabel = HorseStatus.ATIVO.label,
                responsibleName = "Lucas Andrade",
                reason = "Chegada ao CTE para temporada de Três Tambores",
                movementDateMillis = now - 45 * dayMs
            )
        )
        movements.forEach { m ->
            batch.set(orgRef.collection(EquiRepository.COL_MOVIMENTACOES_CAVALOS).document(), m.toCreateMap())
        }

        // Manutenção & Estrutura da Propriedade
        val maintTasks = listOf(
            MaintenanceTask(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                title = "Cerca de régua quebrada no Piquete 03",
                area = MaintenanceArea.CERCA.name,
                priority = MaintenancePriority.URGENTE.name,
                status = MaintenanceStatus.ABERTO.name,
                description = "Duas tábuas soltas próximo à porteira lateral — risco de fuga.",
                reportedBy = "José (Tratador)",
                assignedTo = "Equipe Campo"
            ),
            MaintenanceTask(
                orgId = orgId, ownerId = ownerId, memberUids = memberUids,
                title = "Limpeza e boia do bebedouro Pavilhão B",
                area = MaintenanceArea.BEBEDOURO.name,
                priority = MaintenancePriority.ALTA.name,
                status = MaintenanceStatus.EM_ANDAMENTO.name,
                description = "Vazão reduzida na válvula automática da Baia 04.",
                reportedBy = "Lucas Andrade",
                assignedTo = "Manutenção"
            )
        )
        maintTasks.forEach { mt ->
            batch.set(orgRef.collection(EquiRepository.COL_MANUTENCAO).document(), mt.toCreateMap())
        }

        batch.commit().await()
    }
}
