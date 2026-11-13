package D.A.P.ERP.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The thread that reads mail, and the timer that keeps the subscription alive.
 * <p>
 * Both exist only while the pipeline is switched on, so an ERP with no mailbox has no extra
 * threads and no scheduled jobs.
 */
@Slf4j
@Configuration
@EnableAsync
@EnableScheduling
@ConditionalOnProperty(prefix = "erp.mail-order", name = "enabled", havingValue = "true")
public class MailOrderAsyncConfig {

    /**
     * One thread, deliberately.
     * <p>
     * Mail arrives at a few an hour at most, and reading one means a call to a model that takes
     * seconds. Doing them one at a time keeps them in the order they arrived, keeps the bill
     * predictable, and means a burst of twenty mails cannot open twenty model calls at once.
     * <p>
     * The queue is what absorbs that burst. When it fills, the caller runs the task itself
     * rather than dropping it - slower, and nothing is lost, which is the right way round for
     * orders.
     */
    @Bean("mailOrderExecutor")
    public TaskExecutor mailOrderExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("mail-order-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        // let a mail being read finish when the app is shutting down
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
