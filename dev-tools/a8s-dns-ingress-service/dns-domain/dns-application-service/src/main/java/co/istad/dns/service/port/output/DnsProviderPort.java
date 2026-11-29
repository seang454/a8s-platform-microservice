package co.istad.dns.service.port.output;

public interface DnsProviderPort {
    String createRecord(String hostname, String type, String target, int ttl, boolean proxied);
    void deleteRecord(String recordId);
}
