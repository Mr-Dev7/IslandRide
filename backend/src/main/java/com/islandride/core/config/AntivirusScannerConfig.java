package com.islandride.core.config;

import com.islandride.core.storage.AntivirusScanner;
import com.islandride.core.storage.ClamAvAntivirusScanner;
import com.islandride.core.storage.DevMockAntivirusScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AntivirusScannerConfig {

    private static final Logger log = LoggerFactory.getLogger(AntivirusScannerConfig.class);

    @Bean
    @ConditionalOnProperty(name = "islandride.storage.antivirus.provider", havingValue = "clamav")
    public AntivirusScanner clamAvScanner(
            @Value("${islandride.storage.antivirus.clamav.host:localhost}") String host,
            @Value("${islandride.storage.antivirus.clamav.port:3310}") int port,
            @Value("${islandride.storage.antivirus.clamav.connection-timeout-ms:3000}") int connTimeout,
            @Value("${islandride.storage.antivirus.clamav.read-timeout-ms:10000}") int readTimeout,
            @Value("${islandride.storage.antivirus.clamav.max-chunk-size:8192}") int maxChunkSize
    ) {
        log.info("Initializing ClamAV Antivirus Daemon scanner targeting {}:{}", host, port);
        return new ClamAvAntivirusScanner(host, port, connTimeout, readTimeout, maxChunkSize);
    }

    @Bean
    @ConditionalOnProperty(name = "islandride.storage.antivirus.provider", havingValue = "mock", matchIfMissing = true)
    public AntivirusScanner devMockScanner() {
        log.info("Initializing DevMock Antivirus Scanner with EICAR threat inspection");
        return new DevMockAntivirusScanner();
    }
}

