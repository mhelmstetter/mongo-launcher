package com.mongodb.launcher.cli;

import com.mongodb.atlas.api.clients.AtlasApiBase;
import com.mongodb.atlas.api.clients.AtlasClustersClient;
import com.mongodb.launcher.config.AtlasProfile;
import com.mongodb.launcher.config.ConfigManager;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.Callable;

@Command(
    name = "status",
    description = "Get cluster status"
)
public class StatusCommand implements Callable<Integer> {
    
    @Option(names = {"-c", "--cluster"}, description = "Cluster name to check (skips interactive prompt)")
    private String clusterName;
    
    @Override
    public Integer call() throws Exception {
        System.out.println("┌─────────────────────────────────────────────┐");
        System.out.println("│          MongoLauncher Status             │");
        System.out.println("│          Cluster Status Checker           │");
        System.out.println("└─────────────────────────────────────────────┘");
        System.out.println();
        
        try {
            ConfigManager configManager = new ConfigManager();
            AtlasProfile defaultProfile = configManager.getDefaultAtlasProfile();
            
            if (defaultProfile == null) {
                System.err.println("No Atlas profile configured. Use 'mongo-launcher config' to set up Atlas credentials.");
                return 1;
            }
            
            AtlasApiBase apiBase = new AtlasApiBase(
                defaultProfile.getApiPublicKey(), 
                defaultProfile.getApiPrivateKey()
            );
            AtlasClustersClient clustersClient = new AtlasClustersClient(apiBase);
            
            // Get all clusters across projects
            List<ClusterInfo> allClusters = new ArrayList<>();
            Map<String, String> projects = clustersClient.getProjects(java.util.Set.of());
            
            if (projects.isEmpty()) {
                System.out.println("No Atlas projects found.");
                return 0;
            }
            
            for (Map.Entry<String, String> project : projects.entrySet()) {
                String projectName = project.getKey();
                String projectId = project.getValue();
                
                List<Map<String, Object>> clusters = clustersClient.getClusters(projectId);
                for (Map<String, Object> cluster : clusters) {
                    allClusters.add(new ClusterInfo(
                        (String) cluster.get("name"),
                        (String) cluster.get("stateName"),
                        (String) cluster.get("mongoDBVersion"),
                        (String) cluster.get("clusterType"),
                        projectName,
                        projectId,
                        cluster
                    ));
                }
            }
            
            if (allClusters.isEmpty()) {
                System.out.println("No clusters found.");
                return 0;
            }
            
            ClusterInfo selectedCluster = null;
            
            // If cluster name provided via option, find it
            if (clusterName != null) {
                selectedCluster = allClusters.stream()
                    .filter(c -> c.name.equals(clusterName))
                    .findFirst()
                    .orElse(null);
                    
                if (selectedCluster == null) {
                    System.err.println("Cluster '" + clusterName + "' not found.");
                    return 1;
                }
            } else {
                // Interactive selection
                System.out.println("Available clusters:");
                System.out.println();
                
                for (int i = 0; i < allClusters.size(); i++) {
                    ClusterInfo cluster = allClusters.get(i);
                    System.out.printf("  %d) %-20s %-10s %s%n", 
                        i + 1, 
                        cluster.name != null ? cluster.name : "<unknown>", 
                        cluster.status != null ? cluster.status : "<unknown>", 
                        cluster.projectName != null ? cluster.projectName : "<unknown>");
                }
                
                System.out.println();
                
                Scanner scanner = new Scanner(System.in);
                while (selectedCluster == null) {
                    System.out.print("Select cluster to check [1-" + allClusters.size() + "]: ");
                    
                    try {
                        String input = scanner.nextLine().trim();
                        if (input.isEmpty()) {
                            System.out.println("Please enter a number.");
                            continue;
                        }
                        
                        int choice = Integer.parseInt(input);
                        if (choice < 1 || choice > allClusters.size()) {
                            System.out.println("Invalid selection. Please enter a number between 1 and " + allClusters.size());
                            continue;
                        }
                        selectedCluster = allClusters.get(choice - 1);
                    } catch (NumberFormatException e) {
                        System.out.println("Please enter a valid number.");
                    } catch (Exception e) {
                        System.err.println("Error reading input: " + e.getMessage());
                        return 1;
                    }
                }
            }
            
            // Get detailed status
            System.out.println();
            System.out.println("Fetching detailed cluster status...");
            
            Map<String, Object> detailedCluster = clustersClient.getCluster(selectedCluster.projectId, selectedCluster.name);
            
            // Display comprehensive status
            System.out.println();
            System.out.println("Cluster Status Report");
            System.out.println("═══════════════════════");
            System.out.println();
            System.out.println("Basic Information:");
            System.out.println("─────────────────");
            System.out.printf("  Name:              %s%n", detailedCluster.get("name") != null ? detailedCluster.get("name") : "<unknown>");
            System.out.printf("  Status:            %s%n", getStatusWithIcon((String)detailedCluster.get("stateName")));
            System.out.printf("  MongoDB Version:   %s%n", detailedCluster.get("mongoDBVersion") != null ? detailedCluster.get("mongoDBVersion") : "<unknown>");
            System.out.printf("  Cluster Type:      %s%n", detailedCluster.get("clusterType") != null ? detailedCluster.get("clusterType") : "<unknown>");
            System.out.printf("  Project:           %s%n", selectedCluster.projectName != null ? selectedCluster.projectName : "<unknown>");
            System.out.println();
            
            // Connection Information
            System.out.println("Connection Information:");
            System.out.println("──────────────────────");
            if (detailedCluster.get("connectionStrings") != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> connStrings = (Map<String, Object>) detailedCluster.get("connectionStrings");
                if (connStrings.get("standardSrv") != null) {
                    System.out.printf("  Connection String: %s%n", connStrings.get("standardSrv"));
                }
            }
            System.out.println();
            
            // Provider Information
            if (detailedCluster.get("providerSettings") != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> providerSettings = (Map<String, Object>) detailedCluster.get("providerSettings");
                System.out.println("Provider Settings:");
                System.out.println("─────────────────");
                System.out.printf("  Cloud Provider:    %s%n", providerSettings.get("providerName") != null ? providerSettings.get("providerName") : "<unknown>");
                System.out.printf("  Instance Size:     %s%n", providerSettings.get("instanceSizeName") != null ? providerSettings.get("instanceSizeName") : "<unknown>");
                System.out.printf("  Region:            %s%n", providerSettings.get("regionName") != null ? providerSettings.get("regionName") : "<unknown>");
                System.out.println();
            }
            
            // Disk Information
            if (detailedCluster.get("diskSizeGB") != null) {
                System.out.println("Storage Information:");
                System.out.println("───────────────────");
                System.out.printf("  Disk Size:         %s GB%n", detailedCluster.get("diskSizeGB") != null ? detailedCluster.get("diskSizeGB") : "<unknown>");
                System.out.println();
            }
            
            // Creation/Modification dates
            System.out.println("Timeline:");
            System.out.println("────────");
            System.out.printf("  Created:           %s%n", detailedCluster.get("createDate") != null ? detailedCluster.get("createDate") : "<unknown>");
            System.out.printf("  Last Modified:     %s%n", detailedCluster.get("modifyDate") != null ? detailedCluster.get("modifyDate") : "<unknown>");
            
        } catch (Exception e) {
            System.err.println("Error checking cluster status: " + e.getMessage());
            return 1;
        }
        
        return 0;
    }
    
    private String getStatusWithIcon(String status) {
        return switch (status != null ? status : "UNKNOWN") {
            case "IDLE" -> "🟢 " + status + " (Ready)";
            case "CREATING" -> "🟡 " + status + " (Provisioning)";
            case "UPDATING" -> "🟡 " + status + " (Updating)";
            case "DELETING" -> "🔴 " + status + " (Being deleted)";
            case "DELETED" -> "⚫ " + status + " (Deleted)";
            case "REPAIRING" -> "🟠 " + status + " (Under maintenance)";
            default -> "❓ " + status;
        };
    }
    
    private static class ClusterInfo {
        final String name;
        final String status;
        final String version;
        final String type;
        final String projectName;
        final String projectId;
        final Map<String, Object> rawData;
        
        ClusterInfo(String name, String status, String version, String type, 
                   String projectName, String projectId, Map<String, Object> rawData) {
            this.name = name;
            this.status = status;
            this.version = version;
            this.type = type;
            this.projectName = projectName;
            this.projectId = projectId;
            this.rawData = rawData;
        }
    }
}