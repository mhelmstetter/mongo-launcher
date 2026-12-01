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
    name = "destroy",
    description = "Destroy a cluster and clean up resources"
)
public class DestroyCommand implements Callable<Integer> {
    
    @Option(names = {"-c", "--cluster"}, description = "Cluster name to destroy (skips interactive prompt)")
    private String clusterName;
    
    @Override
    public Integer call() throws Exception {
        System.out.println("┌─────────────────────────────────────────────┐");
        System.out.println("│          MongoLauncher Destroyer          │");
        System.out.println("│         Cluster Destruction Tool          │");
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
                        projectName,
                        projectId
                    ));
                }
            }
            
            if (allClusters.isEmpty()) {
                System.out.println("No clusters found to destroy.");
                return 0;
            }
            
            ClusterInfo selectedCluster = null;
            Scanner scanner = new Scanner(System.in);
            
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
                
                while (selectedCluster == null) {
                    System.out.print("Select cluster to destroy [1-" + allClusters.size() + "]: ");
                    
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
            
            // Confirmation
            System.out.println();
            System.out.println("⚠️  WARNING: This will permanently destroy the cluster!");
            System.out.println();
            System.out.println("Cluster Details:");
            System.out.println("─────────────────");
            System.out.println("  Name:    " + (selectedCluster.name != null ? selectedCluster.name : "<unknown>"));
            System.out.println("  Status:  " + (selectedCluster.status != null ? selectedCluster.status : "<unknown>"));
            System.out.println("  Project: " + (selectedCluster.projectName != null ? selectedCluster.projectName : "<unknown>"));
            System.out.println();
            System.out.print("Are you sure you want to destroy this cluster? Type 'yes' to confirm: ");
            
            String confirmation = scanner.nextLine().trim();
            
            if (!confirmation.equalsIgnoreCase("yes")) {
                System.out.println("Cluster destruction cancelled.");
                return 0;
            }
            
            System.out.println();
            System.out.println("Destroying cluster '" + selectedCluster.name + "'...");
            
            try {
                Map<String, Object> response = clustersClient.deleteCluster(selectedCluster.projectId, selectedCluster.name);
                
                System.out.println("✅ Cluster deletion initiated successfully!");
                System.out.println();
                System.out.println("Cluster Details:");
                System.out.println("─────────────────");
                System.out.println("  Name:       " + (response.get("name") != null ? response.get("name") : "<unknown>"));
                System.out.println("  Status:     " + (response.get("stateName") != null ? response.get("stateName") : "<unknown>"));
                System.out.println("  Project:    " + (selectedCluster.projectName != null ? selectedCluster.projectName : "<unknown>"));
                System.out.println();
                System.out.println("💡 Note: Cluster deletion may take several minutes to complete.");
                System.out.println("   You can monitor progress with: mongo-launcher list");
                
            } catch (Exception e) {
                System.err.println("❌ Failed to delete cluster: " + e.getMessage());
                return 1;
            }
            
        } catch (Exception e) {
            System.err.println("Error during cluster destruction: " + e.getMessage());
            return 1;
        }
        
        return 0;
    }
    
    private static class ClusterInfo {
        final String name;
        final String status;
        final String projectName;
        final String projectId;
        
        ClusterInfo(String name, String status, String projectName, String projectId) {
            this.name = name;
            this.status = status;
            this.projectName = projectName;
            this.projectId = projectId;
        }
    }
}