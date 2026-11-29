package com.islandride.core.storage;

import com.islandride.administration.service.AuditLogService;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.inventory.domain.DocumentVerificationStatus;
import com.islandride.inventory.domain.Vehicle;
import com.islandride.inventory.domain.VehicleDocument;
import com.islandride.inventory.domain.VehicleImage;
import com.islandride.inventory.repository.VehicleDocumentRepository;
import com.islandride.inventory.repository.VehicleImageRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.BusinessDocument;
import com.islandride.partner.repository.BusinessDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test for AntivirusScanningService using standard Java test doubles and JDK dynamic proxies.
 * Completely eliminates JDK 25 dynamic ByteBuddy agent attachment and named-pipe deadlocks.
 */
class AntivirusScanningServiceTest {

    private StubAntivirusScanner scanner;
    private StubMediaStorageService mediaStorageService;
    private StubAuditLogService auditLogService;
    private FileScanLogRepository scanLogRepository;
    private BusinessDocumentRepository businessDocumentRepository;
    private VehicleDocumentRepository vehicleDocumentRepository;
    private VehicleImageRepository vehicleImageRepository;

    private final Map<String, Object> businessDocStore = new HashMap<>();
    private final Map<String, Object> vehicleDocStore = new HashMap<>();
    private final Map<String, Object> vehicleImageStore = new HashMap<>();

    private AntivirusScanningService scanningService;

    @BeforeEach
    void setUp() {
        businessDocStore.clear();
        vehicleDocStore.clear();
        vehicleImageStore.clear();

        scanner = new StubAntivirusScanner();
        mediaStorageService = new StubMediaStorageService();
        auditLogService = new StubAuditLogService();

        scanLogRepository = createRepoProxy(FileScanLogRepository.class, new HashMap<>());
        businessDocumentRepository = createRepoProxy(BusinessDocumentRepository.class, businessDocStore);
        vehicleDocumentRepository = createRepoProxy(VehicleDocumentRepository.class, vehicleDocStore);
        vehicleImageRepository = createRepoProxy(VehicleImageRepository.class, vehicleImageStore);

        scanningService = new AntivirusScanningService(
                scanner,
                mediaStorageService,
                scanLogRepository,
                businessDocumentRepository,
                vehicleDocumentRepository,
                vehicleImageRepository,
                auditLogService,
                false
        );
    }

    @Test
    @DisplayName("Clean business document is promoted to private storage")
    void cleanBusinessDocumentPromoted() {
        Business business = new Business();
        business.setId(10L);
        business.setPublicId("biz-10");

        BusinessDocument doc = new BusinessDocument();
        doc.setId(1L);
        doc.setPublicId("doc-pub-1");
        doc.setBusiness(business);
        doc.setQuarantineKey("quarantine/doc-1.pdf");
        doc.setDocumentUrl("quarantine/doc-1.pdf");
        doc.setFileName("rc.pdf");
        doc.setScanStatus(ScanStatus.PENDING);

        businessDocStore.put("doc-pub-1", doc);
        businessDocStore.put("1", doc);

        mediaStorageService.bytesToReturn = new byte[]{1, 2, 3};
        scanner.nextResult = ScanResult.clean("TestScanner", "OK", 5);

        ScanResult result = scanningService.scanBusinessDocument("doc-pub-1");

        assertTrue(result.isClean());
        assertTrue(mediaStorageService.promoteCalled);
        assertEquals("quarantine/doc-1.pdf", mediaStorageService.promotedQuarantineKey);
        assertEquals(MediaVisibility.PRIVATE, mediaStorageService.promotedVisibility);
        assertTrue(mediaStorageService.promotedTargetKey.startsWith("business-docs/biz-10/"));
        assertEquals(ScanStatus.CLEAN, doc.getScanStatus());
        assertNull(doc.getQuarantineKey());
    }

    @Test
    @DisplayName("Infected business document remains in quarantine and is marked REJECTED")
    void infectedBusinessDocumentQuarantinedAndRejected() {
        Business business = new Business();
        business.setId(10L);
        business.setPublicId("biz-10");

        BusinessDocument doc = new BusinessDocument();
        doc.setId(2L);
        doc.setPublicId("doc-pub-2");
        doc.setBusiness(business);
        doc.setQuarantineKey("quarantine/malware.exe");
        doc.setDocumentUrl("quarantine/malware.exe");
        doc.setFileName("malware.exe");
        doc.setScanStatus(ScanStatus.PENDING);
        doc.setVerificationStatus("PENDING");

        businessDocStore.put("doc-pub-2", doc);
        businessDocStore.put("2", doc);

        mediaStorageService.bytesToReturn = new byte[]{1, 2, 3};
        scanner.nextResult = ScanResult.infected("TestScanner", "Eicar.Test", 10);

        ScanResult result = scanningService.scanBusinessDocument("doc-pub-2");

        assertEquals(ScanStatus.INFECTED, result.status());
        assertFalse(mediaStorageService.promoteCalled);
        assertEquals(ScanStatus.INFECTED, doc.getScanStatus());
        assertEquals("REJECTED", doc.getVerificationStatus());
        assertEquals("MALWARE_DETECTED", auditLogService.lastAction);
        assertEquals("BusinessDocument", auditLogService.lastEntityName);
        assertEquals("doc-pub-2", auditLogService.lastEntityId);
    }

    @Test
    @DisplayName("Clean vehicle image is promoted to public storage")
    void cleanVehicleImagePromoted() {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(5L);
        vehicle.setPublicId("veh-5");

        VehicleImage img = new VehicleImage();
        img.setId(20L);
        img.setPublicId("img-pub-1");
        img.setVehicle(vehicle);
        img.setQuarantineKey("quarantine/photo.jpg");
        img.setStorageKey("quarantine/photo.jpg");
        img.setOriginalFilename("photo.jpg");
        img.setScanStatus(ScanStatus.PENDING);

        vehicleImageStore.put("img-pub-1", img);
        vehicleImageStore.put("20", img);

        mediaStorageService.bytesToReturn = new byte[]{10, 20};
        scanner.nextResult = ScanResult.clean("TestScanner", "Clean", 3);

        ScanResult result = scanningService.scanVehicleImage("img-pub-1");

        assertTrue(result.isClean());
        assertTrue(mediaStorageService.promoteCalled);
        assertEquals("quarantine/photo.jpg", mediaStorageService.promotedQuarantineKey);
        assertEquals(MediaVisibility.PUBLIC, mediaStorageService.promotedVisibility);
        assertTrue(mediaStorageService.promotedTargetKey.startsWith("vehicles/veh-5/"));
        assertEquals(ScanStatus.CLEAN, img.getScanStatus());
    }

    @Test
    @DisplayName("Clean vehicle document is promoted to private storage")
    void cleanVehicleDocumentPromoted() {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(8L);
        vehicle.setPublicId("veh-8");

        VehicleDocument doc = new VehicleDocument();
        doc.setId(30L);
        doc.setPublicId("vdoc-pub-1");
        doc.setVehicle(vehicle);
        doc.setQuarantineKey("quarantine/rc.pdf");
        doc.setStorageKey("quarantine/rc.pdf");
        doc.setOriginalFilename("rc.pdf");
        doc.setScanStatus(ScanStatus.PENDING);
        doc.setVerificationStatus(DocumentVerificationStatus.PENDING);

        vehicleDocStore.put("vdoc-pub-1", doc);
        vehicleDocStore.put("30", doc);

        mediaStorageService.bytesToReturn = new byte[]{5, 6, 7};
        scanner.nextResult = ScanResult.clean("TestScanner", "Clean", 4);

        ScanResult result = scanningService.scanVehicleDocument("vdoc-pub-1");

        assertTrue(result.isClean());
        assertTrue(mediaStorageService.promoteCalled);
        assertEquals("quarantine/rc.pdf", mediaStorageService.promotedQuarantineKey);
        assertEquals(MediaVisibility.PRIVATE, mediaStorageService.promotedVisibility);
        assertTrue(mediaStorageService.promotedTargetKey.startsWith("vehicle-docs/veh-8/"));
        assertEquals(ScanStatus.CLEAN, doc.getScanStatus());
    }

    @Test
    @DisplayName("Health check queries scanner availability and storage provider")
    void storageAndScannerHealth() {
        scanner.available = true;
        scanner.name = "DevMockAntivirusScanner";

        var health = scanningService.getStorageAndScannerHealth();

        assertEquals(true, health.get("scannerAvailable"));
        assertEquals("DevMockAntivirusScanner", health.get("scannerName"));
        assertEquals("local", health.get("storageProvider"));
    }

    @Test
    @DisplayName("Rescan resets status to PENDING and triggers scan")
    void rescanResetsAndTriggersScan() {
        Business business = new Business();
        business.setId(15L);
        business.setPublicId("biz-15");

        BusinessDocument doc = new BusinessDocument();
        doc.setId(15L);
        doc.setPublicId("doc-rescan-1");
        doc.setBusiness(business);
        doc.setQuarantineKey("quarantine/rescan.pdf");
        doc.setDocumentUrl("quarantine/rescan.pdf");
        doc.setFileName("rescan.pdf");
        doc.setScanStatus(ScanStatus.FAILED);

        businessDocStore.put("doc-rescan-1", doc);
        businessDocStore.put("15", doc);

        mediaStorageService.bytesToReturn = new byte[]{1, 2};
        scanner.nextResult = ScanResult.clean("TestScanner", "OK", 5);

        ScanResult result = scanningService.rescan("BUSINESS_DOCUMENT", "doc-rescan-1");

        assertTrue(result.isClean());
        assertEquals(ScanStatus.CLEAN, doc.getScanStatus());
    }

    @Test
    @DisplayName("Rescan rejects unsupported entity type")
    void rescanRejectsInvalidEntity() {
        assertThrows(BusinessRuleException.class, () ->
                scanningService.rescan("UNSUPPORTED_TYPE", "pub-1"));
    }

    // -------------------------------------------------------------------------
    // Test Doubles / Stubs (Pure Java, No Bytecode/Agent Reflection)
    // -------------------------------------------------------------------------

    static class StubAntivirusScanner implements AntivirusScanner {
        ScanResult nextResult;
        boolean available = true;
        String name = "TestScanner";

        @Override public String getScannerName() { return name; }
        @Override public boolean isAvailable() { return available; }
        @Override public ScanResult scan(byte[] fileBytes, String filename) { return nextResult; }
        @Override public ScanResult scan(InputStream fileStream, String filename) { return nextResult; }
    }

    static class StubMediaStorageService implements MediaStorageService {
        byte[] bytesToReturn = new byte[0];
        boolean promoteCalled = false;
        String promotedQuarantineKey;
        MediaVisibility promotedVisibility;
        String promotedTargetKey;

        @Override public String getProviderName() { return "local"; }
        @Override public byte[] loadBytes(MediaVisibility visibility, String storageKey) { return bytesToReturn; }
        @Override public void promoteFromQuarantine(String quarantineKey, MediaVisibility targetVisibility, String targetKey) {
            this.promoteCalled = true;
            this.promotedQuarantineKey = quarantineKey;
            this.promotedVisibility = targetVisibility;
            this.promotedTargetKey = targetKey;
        }

        @Override public StoredMediaObject storeQuarantined(String folderPrefix, MultipartFile file) { return null; }
        @Override public StoredMediaObject store(MediaVisibility visibility, String folderPrefix, MultipartFile file) { return null; }
        @Override public StoredMediaObject storeImage(String folderPrefix, MultipartFile file) { return null; }
        @Override public StoredMediaObject storeDocument(String folderPrefix, MultipartFile file) { return null; }
        @Override public StoredMediaObject storeBytes(MediaVisibility visibility, String storageKey, byte[] content, String contentType, String originalFilename) { return null; }
        @Override public InputStream openStream(MediaVisibility visibility, String storageKey) { return null; }
        @Override public void deleteQuietly(MediaVisibility visibility, String storageKey) {}
        @Override public boolean exists(MediaVisibility visibility, String storageKey) { return true; }
        @Override public String createSignedAccessToken(MediaVisibility visibility, String storageKey, Long requesterId, Duration ttl) { return "token"; }
        @Override public boolean verifySignedAccessToken(String token, MediaVisibility visibility, String storageKey, Long requesterId) { return true; }
        @Override public String generatePresignedDownloadUrl(MediaVisibility visibility, String storageKey, Duration ttl) { return "url"; }
    }

    static class StubAuditLogService extends AuditLogService {
        String lastAction;
        String lastEntityName;
        String lastEntityId;

        public StubAuditLogService() {
            super(null, null);
        }

        @Override
        public void record(Long actorUserId, String action, String entityName, String entityId, Map<String, Object> oldValues, Map<String, Object> newValues) {
            this.lastAction = action;
            this.lastEntityName = entityName;
            this.lastEntityId = entityId;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T createRepoProxy(Class<T> repoInterface, Map<String, Object> store) {
        return (T) Proxy.newProxyInstance(
                repoInterface.getClassLoader(),
                new Class<?>[]{repoInterface},
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    if ("save".equals(methodName)) {
                        return args[0];
                    }
                    if ("findByPublicId".equals(methodName)) {
                        String pubId = (String) args[0];
                        return Optional.ofNullable(store.get(pubId));
                    }
                    if ("findById".equals(methodName)) {
                        Object id = args[0];
                        return Optional.ofNullable(store.get(String.valueOf(id)));
                    }
                    if ("toString".equals(methodName)) {
                        return "RepoProxy<" + repoInterface.getSimpleName() + ">";
                    }
                    return null;
                }
        );
    }
}
