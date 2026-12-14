package cl.duoc.ms_apiGateway.config;

import com.netflix.discovery.EurekaClient;
import com.netflix.discovery.shared.Application;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "eureka.client.enabled", havingValue = "true", matchIfMissing = true)
public class DiscoveryWarmupLifecycle implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(DiscoveryWarmupLifecycle.class);
    private static final List<String> REQUIRED_SERVICES = List.of(
            "MS-USERS",
            "MS-AUTH",
            "MS-CLASSES",
            "MS-PLANS",
            "MS-SUBSCRIPTION",
            "MS-RESERVATION",
            "MS.ASISTENCIA"
    );

    private final EurekaClient eurekaClient;
    private boolean running;

    public DiscoveryWarmupLifecycle(EurekaClient eurekaClient) {
        this.eurekaClient = eurekaClient;
    }

    @Override
    public void start() {
        long deadline = System.nanoTime() + 75_000_000_000L;
        while (System.nanoTime() < deadline) {
            if (servicesReady()) {
                log.info("Los microservicios ya están en Eureka. El gateway empieza a recibir tráfico.");
                running = true;
                return;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        log.warn("El gateway abre sin confirmar todos los microservicios en Eureka.");
        running = true;
    }

    private boolean servicesReady() {
        try {
            for (String service : REQUIRED_SERVICES) {
                Application application = eurekaClient.getApplication(service);
                if (application == null || application.getInstances().isEmpty()) {
                    return false;
                }
            }
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return SmartLifecycle.DEFAULT_PHASE - 1;
    }
}
