package co.istad.provisioner.infrastructure.adapter;

import co.istad.provisioner.infrastructure.config.ProvisionerProperties;
import co.istad.provisioner.service.port.output.ProvisionerDiscoveryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Discovers available provider secret key names from ~/.a8s/secrets.properties
 * (strictly never returning raw secret values) and available OpenTofu modules from modulesDir.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FileSystemProvisionerDiscoveryAdapter implements ProvisionerDiscoveryPort {

    private static final Set<String> NON_PROVISIONER_KEYS = Set.of(
            "ARGOCD_TOKEN",
            "GITOPS_GITHUB_TOKEN",
            "MAIL_USERNAME",
            "MAIL_PASSWORD"
    );

    private final ProvisionerProperties properties;

    @Override
    public DiscoveryResult discover() {
        return new DiscoveryResult(discoverSecretKeys(), discoverModules());
    }

    private List<DiscoveredSecretKey> discoverSecretKeys() {
        List<DiscoveredSecretKey> keys = new ArrayList<>();
        Path secretsFile = Path.of(System.getProperty("user.home"), ".a8s", "secrets.properties");
        if (!Files.isRegularFile(secretsFile)) {
            return keys;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(secretsFile)) {
            props.load(in);
            for (String key : props.stringPropertyNames()) {
                String trimmedKey = key.trim();
                if (trimmedKey.isEmpty() || NON_PROVISIONER_KEYS.contains(trimmedKey.toUpperCase())) {
                    continue;
                }
                // Ignore endpoint-only helper keys if desired? Keep them or focus on token/key/secret?
                // Keep all non-platform keys so admins see every configured credential ref.
                String val = props.getProperty(key, "").trim();
                boolean configured = !val.isEmpty() && !isPlaceholder(val);
                keys.add(new DiscoveredSecretKey(trimmedKey, inferKind(trimmedKey), configured));
            }
            keys.sort(Comparator.comparing(DiscoveredSecretKey::key));
        } catch (Exception ex) {
            log.warn("Could not read secret key names from {}: {}", secretsFile, ex.getMessage());
        }
        return keys;
    }

    private List<DiscoveredModule> discoverModules() {
        List<DiscoveredModule> modules = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        if (properties.getKubesprayRepoDir() != null && !properties.getKubesprayRepoDir().isBlank()) {
            scanModuleDir(Path.of(properties.getKubesprayRepoDir(), "k8s_infrastructure", "providers"), modules, seen);
        }
        modules.sort(Comparator.comparing(DiscoveredModule::folderName));
        return modules;
    }

    private void scanModuleDir(Path dirPath, List<DiscoveredModule> target, Set<String> seen) {
        if (!Files.isDirectory(dirPath)) {
            return;
        }
        try (Stream<Path> stream = Files.list(dirPath)) {
            stream.filter(Files::isDirectory)
                    .filter(dir -> Files.isRegularFile(dir.resolve("main.tf")))
                    .forEach(dir -> {
                        String name = dir.getFileName().toString();
                        if (seen.add(name)) {
                            target.add(new DiscoveredModule(name, inferKind(name)));
                        }
                    });
        } catch (Exception ex) {
            log.warn("Could not scan OpenTofu modules directory {}: {}", dirPath, ex.getMessage());
        }
    }

    private boolean isPlaceholder(String value) {
        String lower = value.toLowerCase();
        return lower.contains("_real_token")
                || lower.contains("xxxxxxxx")
                || lower.contains("your_")
                || lower.equals("changeme");
    }

    private String inferKind(String name) {
        String upper = name.toUpperCase();
        if (upper.contains("PROXMOX") || upper.contains("BAREMETAL") || upper.contains("ONPREM")
                || upper.contains("VSPHERE") || upper.contains("OPENSTACK") || upper.contains("LIBVIRT") || upper.contains("KVM")) {
            return "ON_PREMISE_DC";
        }
        return "CLOUD";
    }
}
