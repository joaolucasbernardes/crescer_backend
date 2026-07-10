package br.com.crescer.backend.config;

import br.com.crescer.backend.reminder.ReminderProperties;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Base do processamento fora do ciclo da requisição (Seção 11): habilita {@code @Async} e
 * {@code @Scheduled} sobre pools próprios e limitados. O executor propaga o contexto da requisição
 * (clínica/autenticação/MDC) para a thread do pool via {@link ContextPropagatingTaskDecorator}, sem
 * o que uma tarefa assíncrona perderia o escopo por clínica (P-06). Falha de tarefa assíncrona é
 * registrada, nunca exposta (P-07).
 */
@Configuration
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties({AsyncProperties.class, ReminderProperties.class})
public class AsyncConfig implements AsyncConfigurer {

  private static final Logger LOG = LoggerFactory.getLogger(AsyncConfig.class);

  private final AsyncProperties props;

  public AsyncConfig(AsyncProperties props) {
    this.props = props;
  }

  /**
   * Executor das tarefas {@code @Async}. É o mesmo bean devolvido em {@link #getAsyncExecutor()}.
   */
  @Bean
  public ThreadPoolTaskExecutor applicationTaskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(props.getCorePoolSize());
    executor.setMaxPoolSize(props.getMaxPoolSize());
    executor.setQueueCapacity(props.getQueueCapacity());
    executor.setThreadNamePrefix(props.getThreadNamePrefix());
    executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
    // Fila cheia: roda na thread chamadora (contrapressão) em vez de descartar a tarefa.
    executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
    // Encerramento gracioso: deixa as tarefas em andamento terminarem no shutdown.
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(props.getAwaitTerminationSeconds());
    return executor;
  }

  /** Agendador dos jobs {@code @Scheduled} (ex.: expirar salas de teleconsulta vencidas). */
  @Bean
  public ThreadPoolTaskScheduler taskScheduler() {
    ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(props.getSchedulerPoolSize());
    scheduler.setThreadNamePrefix("crescer-sched-");
    scheduler.setWaitForTasksToCompleteOnShutdown(true);
    scheduler.setAwaitTerminationSeconds(props.getAwaitTerminationSeconds());
    return scheduler;
  }

  @Override
  public Executor getAsyncExecutor() {
    // Classe @Configuration: a chamada é interceptada e devolve o singleton, não um novo executor.
    return applicationTaskExecutor();
  }

  @Override
  public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
    return (throwable, method, params) ->
        LOG.error("Falha em tarefa assíncrona {}", method.getName(), throwable);
  }
}
