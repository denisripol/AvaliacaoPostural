package br.com.alinealves.avaliacaopostural.data.di

import android.content.Context
import androidx.room.Room
import br.com.alinealves.avaliacaopostural.data.local.db.AppDatabase
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AlunoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ProfissionalDao
import br.com.alinealves.avaliacaopostural.data.local.security.ChaveBancoProvider
import br.com.alinealves.avaliacaopostural.data.repository.AlunoRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.repository.ProfissionalRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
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
            .build()
    }

    @Provides
    fun provideAlunoDao(db: AppDatabase): AlunoDao = db.alunoDao()

    @Provides
    fun provideProfissionalDao(db: AppDatabase): ProfissionalDao = db.profissionalDao()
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
}
