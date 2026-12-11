package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AlunoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AvaliacaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ConclusaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AchadoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.MedidaEntity
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ProfissionalDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.RecorteDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.CamadaRecorteEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.CapturaAnaliseEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.FotoAvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.PontoAnatomicoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.ProfissionalEntity

/**
 * Banco local criptografado (SQLCipher). O schema de cada versão é exportado em `data/schemas/`.
 * Toda mudança de schema exige incrementar `version` e escrever a migração (sem destrutivas).
 *
 * v1: aluno, profissional
 * v2: avaliacao, foto_avaliacao (Etapa 2)
 * v3: ponto_anatomico; foto_avaliacao.analisada_em e modelo_pose (Etapa 3)
 * v4: foto_avaliacao.linha_prumo_x, topo_cabeca_y, base_y (simetrógrafo, Etapa 4)
 * v5: camada_recorte, captura_analise (recorte de segmentos, Etapa 5.1)
 * v6: achado, medida; avaliacao.aprovada_em e versao_app (conclusão e aprovação, Etapa 7)
 */
@Database(
    entities = [
        AlunoEntity::class,
        ProfissionalEntity::class,
        AvaliacaoEntity::class,
        FotoAvaliacaoEntity::class,
        PontoAnatomicoEntity::class,
        CamadaRecorteEntity::class,
        CapturaAnaliseEntity::class,
        AchadoEntity::class,
        MedidaEntity::class,
    ],
    version = 7,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alunoDao(): AlunoDao
    abstract fun profissionalDao(): ProfissionalDao
    abstract fun avaliacaoDao(): AvaliacaoDao
    abstract fun recorteDao(): RecorteDao
    abstract fun conclusaoDao(): ConclusaoDao

    companion object {
        const val NOME_ARQUIVO = "avaliacao_postural.db"
    }
}
