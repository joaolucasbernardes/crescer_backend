package br.com.crescer.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ajuste dos pools que rodam o trabalho fora do ciclo da requisição (Seção 11): o executor das
 * tarefas {@code @Async} e o agendador dos jobs {@code @Scheduled}. Os limites são conservadores
 * por padrão; sobem por ambiente conforme a carga real (e-mail, push, lembretes, relatórios).
 */
@ConfigurationProperties(prefix = "crescer.async")
public class AsyncProperties {

  /** Threads mantidas sempre vivas no executor de tarefas assíncronas. */
  private int corePoolSize = 2;

  /** Teto de threads do executor quando a fila enche. */
  private int maxPoolSize = 8;

  /**
   * Tamanho da fila antes de estourar o teto de threads. Cheia, a tarefa roda na própria thread que
   * a submeteu (CallerRuns) — cria contrapressão em vez de descartar trabalho silenciosamente.
   */
  private int queueCapacity = 200;

  /** Threads do agendador de jobs {@code @Scheduled} (rodam em paralelo entre si). */
  private int schedulerPoolSize = 2;

  private String threadNamePrefix = "crescer-async-";

  /**
   * Quanto esperar as tarefas em andamento terminarem no shutdown antes de forçar o encerramento.
   */
  private int awaitTerminationSeconds = 20;

  public int getCorePoolSize() {
    return corePoolSize;
  }

  public void setCorePoolSize(int corePoolSize) {
    this.corePoolSize = corePoolSize;
  }

  public int getMaxPoolSize() {
    return maxPoolSize;
  }

  public void setMaxPoolSize(int maxPoolSize) {
    this.maxPoolSize = maxPoolSize;
  }

  public int getQueueCapacity() {
    return queueCapacity;
  }

  public void setQueueCapacity(int queueCapacity) {
    this.queueCapacity = queueCapacity;
  }

  public int getSchedulerPoolSize() {
    return schedulerPoolSize;
  }

  public void setSchedulerPoolSize(int schedulerPoolSize) {
    this.schedulerPoolSize = schedulerPoolSize;
  }

  public String getThreadNamePrefix() {
    return threadNamePrefix;
  }

  public void setThreadNamePrefix(String threadNamePrefix) {
    this.threadNamePrefix = threadNamePrefix;
  }

  public int getAwaitTerminationSeconds() {
    return awaitTerminationSeconds;
  }

  public void setAwaitTerminationSeconds(int awaitTerminationSeconds) {
    this.awaitTerminationSeconds = awaitTerminationSeconds;
  }
}
