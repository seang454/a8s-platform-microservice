package co.istad.security.service.port.output;

public interface ScannerEnginePort {
    ScanResult executeScan(String containerImage);

    record ScanResult(int critical, int high, int medium, int low, String reportJson) {}
}
