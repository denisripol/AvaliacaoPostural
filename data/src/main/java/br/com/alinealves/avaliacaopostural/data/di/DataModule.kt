package br.com.alinealves.avaliacaopostural.data.di

import android.content.Context
import androidx.room.Room
import br.com.alinealves.avaliacaopostural.data.imagem.ArmazenamentoFotosImpl
import br.com.alinealves.avaliacaopostural.data.local.db.AppDatabase
import br.com.alinealves.avaliacaopostural.data.local.db.MIGRACOES_MANUAIS
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AlunoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AvaliacaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ProfissionalDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.RecorteDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ConclusaoDao
import br.com.alinealves.avaliacaopostural.data.repository.ConclusaoRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.repository.ConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.conclusion.ConclusionWriter
import br.com.alinealves.avaliacaopostural.domain.conclusion.TemplateConclusionWriter
import br.com.alinealves.avaliacaopostural.domain.laudo.GeradorLaudo
import br.com.alinealves.avaliacaopostural.data.laudo.GeradorLaudoPdf
import br.com.alinealves.avaliacaopostural.data.local.security.ChaveBancoProvider
import br.com.alinealves.avaliacaopostural.data.local.security.CriptografiaArquivos
import br.com.alinealves.avaliacaopostural.data.local.security.TinkProvider
import br.com.alinealves.avaliacaopostural.data.pose.AnalisadorImagemImpl
import br.com.alinealves.avaliacaopostural.data.pose.MediaPipePoseDetector
import br.com.alinealves.avaliacaopostural.data.protocolo.ProtocoloRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.recorte.ArmazenamentoRecortesImpl
import br.com.alinealves.avaliacaopostural.data.recorte.MediaPipeSegmentador
import br.com.alinealves.avaliacaopostural.data.repository.RecorteRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.pose.AnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.pose.PoseDetector
import br.com.alinealves.avaliacaopostural.data.repository.AlunoRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.repository.AvaliacaoRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.repository.ProfissionalRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.repository.RegrasRepository
import br.com.alinealves.avaliacaopostural.data.regras.RegrasRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoRecortes
import br.com.alinealves.avaliacaopostural.domain.repository.RecorteRepository
import br.com.alinealves.avaliacaopostural.domain.repository.SegmentadorPessoa
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        System.loadLibrary("sqlcipher")
        val senha = ChaveBancoProvider(context).obterSenha()
        return Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NOME_ARQUIVO)
            .openHelperFactory(SupportOpenHelperFactory(senha))
            .addMigrations(*MIGRACOES_MANUAIS)
            .build()
    }

    @Provides
    fun provideAlunoDao(db: AppDatabase): AlunoDao = db.alunoDao()

    @Provides
    fun provideProfissionalDao(db: AppDatabase): ProfissionalDao = db.profissionalDao()

    @Provides
    fun provideAvaliacaoDao(db: AppDatabase): AvaliacaoDao = db.avaliacaoDao()

    @Provides
    fun provideRecorteDao(db: AppDatabase): RecorteDao = db.recorteDao()

    @Provides
    fun provideConclusaoDao(db: AppDatabase): ConclusaoDao = db.conclusaoDao()

    @Provides
    @Singleton
    fun provideCriptografiaArquivos(@ApplicationContext context: Context): CriptografiaArquivos =
        CriptografiaArquivos(TinkProvider.streamingAead(context))
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAlunoRepository(impl: AlunoRepositoryImpl): AlunoRepository

    @Binds
    @Singleton
    abstract fun bindProfissionalRepository(impl: ProfissionalRepositoryImpl): ProfissionalRepository

    @Binds
    @Singleton
    abstract fun bindAvaliacaoRepository(impl: AvaliacaoRepositoryImpl): AvaliacaoRepository

    @Binds
    abstract fun bindArmazenamentoFotos(impl: ArmazenamentoFotosImpl): ArmazenamentoFotos

    @Binds
    abstract fun bindProtocoloRepository(impl: ProtocoloRepositoryImpl): ProtocoloRepository

    @Binds
    abstract fun bindRegrasRepository(impl: RegrasRepositoryImpl): RegrasRepository

    @Binds
    abstract fun bindConclusaoRepository(impl: ConclusaoRepositoryImpl): ConclusaoRepository

    /** MVP: template offline. Fase 2: LlmConclusionWriter (backend próprio). */
    @Binds
    abstract fun bindConclusionWriter(impl: TemplateConclusionWriter): ConclusionWriter

    @Binds
    abstract fun bindGeradorLaudo(impl: GeradorLaudoPdf): GeradorLaudo

    /** Fase 2: trocar por um detector próprio é só mudar este binding. */
    @Binds
    abstract fun bindPoseDetector(impl: MediaPipePoseDetector): PoseDetector

    @Binds
    abstract fun bindAnalisadorImagem(impl: AnalisadorImagemImpl): AnalisadorImagem

    @Binds
    @Singleton
    abstract fun bindRecorteRepository(impl: RecorteRepositoryImpl): RecorteRepository

    @Binds
    abstract fun bindArmazenamentoRecortes(impl: ArmazenamentoRecortesImpl): ArmazenamentoRecortes

    @Binds
    abstract fun bindSegmentadorPessoa(impl: MediaPipeSegmentador): SegmentadorPessoa
}
