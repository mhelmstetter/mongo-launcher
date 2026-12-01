package com.mongodb.launcher.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.launcher.*;
import com.mongodb.launcher.atlas.AtlasClusterLauncher;
import com.mongodb.launcher.config.AtlasProfile;
import com.mongodb.launcher.config.AtlasProfile.AtlasProject;
import com.mongodb.launcher.config.ConfigManager;
import com.mongodb.launcher.config.InteractivePrompt;
import com.mongodb.launcher.local.LocalClusterLauncher;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;

@Command(
    name = "launch",
    description = "Launch a MongoDB cluster"
)
public class LaunchCommand implements Callable<Integer> {
    
    @Parameters(index = "0", description = "Cluster specification file (JSON)", arity = "0..1")
    private File specFile;
    
    @Option(names = {"-t", "--type"}, description = "Cluster type: atlas, local")
    private String type;
    
    @Option(names = {"-n", "--name"}, description = "Cluster name")
    private String name;
    
    @Option(names = {"--mongo-version"}, description = "MongoDB version", defaultValue = "7.0")
    private String mongoVersion;
    
    @Option(names = {"-p", "--port"}, description = "Port (local clusters only)", defaultValue = "27017")
    private int port;
    
    @Option(names = {"--replica-set-size"}, description = "Replica set size (local clusters only)", defaultValue = "3")
    private int replicaSetSize;
    
    @Option(names = {"--project-id"}, description = "Atlas project ID (atlas clusters only)")
    private String projectId;
    
    @Option(names = {"--profile"}, description = "Atlas profile name (atlas clusters only)")
    private String profileName;
    
    @Option(names = {"--instance-size"}, description = "Atlas instance size (atlas clusters only)", defaultValue = "M10")
    private String instanceSize;
    
    @Option(names = {"--non-interactive"}, description = "Disable interactive prompts")
    private boolean nonInteractive;
    
    @Option(names = {"--count"}, description = "Number of clusters to launch with the same configuration", defaultValue = "1")
    private int clusterCount;
    
    @Option(names = {"--name-pattern"}, description = "Name pattern for multiple clusters (use {i} for index, e.g., 'myapp-{i}')")
    private String namePattern;
    
    @Override
    public Integer call() throws Exception {
        ConfigManager configManager = new ConfigManager();
        
        ClusterManager manager = new ClusterManager(List.of(
            new AtlasClusterLauncher(),
            new LocalClusterLauncher()
        ));
        
        // Validate multi-cluster options
        if (clusterCount < 1) {
            System.err.println("Cluster count must be at least 1");
            return 1;
        }
        
        if (clusterCount > 10) {
            System.err.println("Cluster count cannot exceed 10 for safety reasons");
            return 1;
        }
        
        if (clusterCount > 1 && namePattern == null && name == null) {
            System.err.println("When launching multiple clusters, either --name-pattern or --name must be specified");
            return 1;
        }
        
        // Launch multiple clusters
        if (clusterCount == 1) {
            return launchSingleCluster(manager, configManager);
        } else {
            return launchMultipleClusters(manager, configManager);
        }
    }
    
    private Integer launchSingleCluster(ClusterManager manager, ConfigManager configManager) {
        ClusterSpec spec;
        
        if (specFile != null && specFile.exists()) {
            ObjectMapper mapper = new ObjectMapper();
            try {
                spec = mapper.readValue(specFile, ClusterSpec.class);
            } catch (Exception e) {
                System.err.println("Failed to read cluster specification file: " + e.getMessage());
                return 1;
            }
        } else {
            spec = createSpecFromOptions(configManager);
        }
        
        try {
            ClusterInstance instance = manager.launch(spec);
            System.out.println("Cluster launched successfully!");
            System.out.println("ID: " + instance.getId());
            System.out.println("Name: " + instance.getName());
            System.out.println("Status: " + instance.getStatus());
            System.out.println("Connection String: " + instance.getConnectionString());
            
            return 0;
        } catch (ClusterLaunchException e) {
            System.err.println("Failed to launch cluster: " + e.getMessage());
            return 1;
        }
    }
    
    private Integer launchMultipleClusters(ClusterManager manager, ConfigManager configManager) {
        System.out.println("Launching " + clusterCount + " clusters with the same configuration...");
        System.out.println();
        
        // Create base spec (without cluster name, we'll set that per cluster)
        ClusterSpec baseSpec;
        if (specFile != null && specFile.exists()) {
            ObjectMapper mapper = new ObjectMapper();
            try {
                baseSpec = mapper.readValue(specFile, ClusterSpec.class);
                System.out.println("Using configuration from: " + specFile.getName());
            } catch (Exception e) {
                System.err.println("Failed to read cluster specification file: " + e.getMessage());
                return 1;
            }
        } else {
            // Allow interactive mode for gathering the base configuration
            boolean interactive = configManager.isInteractiveMode() && !nonInteractive;
            if (interactive) {
                System.out.println("Please configure the shared settings for all " + clusterCount + " clusters:");
                System.out.println();
            }
            baseSpec = createSpecFromOptions(configManager);
            
            if (interactive) {
                System.out.println();
                System.out.println("This configuration will be used for all " + clusterCount + " clusters.");
                System.out.println();
                System.out.println("Clusters to be created:");
                for (int i = 1; i <= clusterCount; i++) {
                    String clusterName = generateClusterName(i);
                    System.out.print("  " + i + ") " + clusterName);
                    if (baseSpec instanceof LocalClusterSpec) {
                        LocalClusterSpec localSpec = (LocalClusterSpec) baseSpec;
                        int port = localSpec.getPort() + (i - 1);
                        System.out.print(" (port: " + port + ")");
                    }
                    System.out.println();
                }
                System.out.println();
                
                InteractivePrompt prompt = new InteractivePrompt(configManager);
                if (!prompt.promptForConfirmation("Proceed with launching " + clusterCount + " clusters?", true)) {
                    System.out.println("Multi-cluster launch cancelled.");
                    return 0;
                }
                System.out.println();
            }
        }
        
        java.util.List<ClusterInstance> launchedClusters = new java.util.ArrayList<>();
        java.util.List<String> failedClusters = new java.util.ArrayList<>();
        
        for (int i = 1; i <= clusterCount; i++) {
            String clusterName = generateClusterName(i);
            System.out.println("Launching cluster " + i + "/" + clusterCount + ": " + clusterName);
            
            try {
                // Clone the base spec and set the cluster name
                ClusterSpec spec = cloneSpecWithName(baseSpec, clusterName, i);
                ClusterInstance instance = manager.launch(spec);
                
                launchedClusters.add(instance);
                System.out.println("✅ " + clusterName + " launched successfully");
                System.out.println("   ID: " + instance.getId());
                System.out.println("   Status: " + instance.getStatus());
                
                // Show relevant details based on cluster type
                if (spec instanceof LocalClusterSpec) {
                    LocalClusterSpec localSpec = (LocalClusterSpec) spec;
                    System.out.println("   Port: " + localSpec.getPort());
                    System.out.println("   Data Path: " + localSpec.getDataPath());
                } else if (spec instanceof AtlasClusterSpec) {
                    AtlasClusterSpec atlasSpec = (AtlasClusterSpec) spec;
                    System.out.println("   Region: " + atlasSpec.getRegion());
                    System.out.println("   Instance Size: " + atlasSpec.getInstanceSize());
                }
                
                System.out.println("   Connection: " + instance.getConnectionString());
                System.out.println();
                
            } catch (ClusterLaunchException e) {
                failedClusters.add(clusterName + ": " + e.getMessage());
                System.err.println("❌ Failed to launch " + clusterName + ": " + e.getMessage());
                System.out.println();
            }
        }
        
        // Summary
        System.out.println("Multi-cluster launch completed!");
        System.out.println("Successfully launched: " + launchedClusters.size() + "/" + clusterCount);
        
        if (!failedClusters.isEmpty()) {
            System.out.println();
            System.out.println("Failed clusters:");
            for (String failure : failedClusters) {
                System.out.println("  - " + failure);
            }
        }
        
        if (!launchedClusters.isEmpty()) {
            System.out.println();
            System.out.println("Successfully launched clusters:");
            for (ClusterInstance instance : launchedClusters) {
                System.out.println("  - " + instance.getName() + " (" + instance.getId() + ")");
            }
        }
        
        return failedClusters.isEmpty() ? 0 : 1;
    }
    
    private String generateClusterName(int index) {
        if (namePattern != null) {
            return namePattern.replace("{i}", String.valueOf(index));
        } else if (name != null) {
            return name + "-" + index;
        } else {
            return "cluster-" + index;
        }
    }
    
    private ClusterSpec cloneSpecWithName(ClusterSpec baseSpec, String clusterName, int index) {
        if (baseSpec instanceof AtlasClusterSpec) {
            AtlasClusterSpec original = (AtlasClusterSpec) baseSpec;
            AtlasClusterSpec cloned = new AtlasClusterSpec(clusterName, original.getMongoVersion());
            
            // Copy all properties
            cloned.setApiPublicKey(original.getApiPublicKey());
            cloned.setApiPrivateKey(original.getApiPrivateKey());
            cloned.setProjectId(original.getProjectId());
            cloned.setCloudProvider(original.getCloudProvider());
            cloned.setRegion(original.getRegion());
            cloned.setInstanceSize(original.getInstanceSize());
            cloned.setTopology(original.getTopology());
            cloned.setWaitForReady(original.isWaitForReady());
            
            return cloned;
        } else if (baseSpec instanceof LocalClusterSpec) {
            LocalClusterSpec original = (LocalClusterSpec) baseSpec;
            LocalClusterSpec cloned = new LocalClusterSpec(clusterName, original.getMongoVersion());
            
            // Copy all properties, adjusting port for multiple local clusters to avoid conflicts
            int adjustedPort = original.getPort() + (index - 1);
            cloned.setPort(adjustedPort);
            cloned.setTopology(original.getTopology());
            cloned.setReplicaSetSize(original.getReplicaSetSize());
            
            // Adjust data and log paths to be unique per cluster
            String originalDataPath = original.getDataPath();
            String originalLogPath = original.getLogPath();
            if (originalDataPath != null) {
                cloned.setDataPath(originalDataPath + "/" + clusterName);
            }
            if (originalLogPath != null) {
                cloned.setLogPath(originalLogPath + "/" + clusterName);
            }
            
            return cloned;
        }
        
        throw new IllegalArgumentException("Unsupported cluster spec type: " + baseSpec.getClass());
    }
    
    private ClusterSpec createSpecFromOptions(ConfigManager configManager) {
        boolean interactive = configManager.isInteractiveMode() && !nonInteractive;
        InteractivePrompt prompt = interactive ? new InteractivePrompt(configManager) : null;
        
        if (interactive && hasMinimalOptions()) {
            prompt.displayWelcomeMessage();
        }
        
        // Skip the final confirmation when creating a base spec for multiple clusters
        boolean skipFinalConfirmation = clusterCount > 1;
        
        // Determine cluster type
        String clusterType = type;
        if (clusterType == null && interactive) {
            clusterType = prompt.promptForClusterType();
        } else if (clusterType == null) {
            clusterType = "local"; // default
        }
        
        // Determine cluster name
        String clusterName = name;
        if (clusterName == null && interactive) {
            clusterName = prompt.promptForClusterName(null);
        } else if (clusterName == null && clusterCount == 1) {
            throw new IllegalArgumentException("Cluster name is required. Use --name option or enable interactive mode.");
        } else if (clusterName == null) {
            // For multi-cluster launches, we'll set names later
            clusterName = "temp-cluster-name";
        }
        
        // Determine MongoDB version
        String version = mongoVersion != null ? mongoVersion : configManager.getDefaultMongoVersion();
        if (interactive && mongoVersion == null) {
            version = prompt.promptForMongoVersion();
        }
        
        ClusterSpec spec;
        
        if ("atlas".equalsIgnoreCase(clusterType)) {
            spec = createAtlasSpec(clusterName, version, configManager, prompt, interactive);
        } else {
            spec = createLocalSpec(clusterName, version, configManager, prompt, interactive);
        }
        
        if (interactive && !skipFinalConfirmation) {
            String topology = spec instanceof LocalClusterSpec ? 
                ((LocalClusterSpec) spec).getTopology().toString().toLowerCase().replace("_", "-") :
                ((AtlasClusterSpec) spec).getTopology().toString().toLowerCase().replace("_", "-");
            prompt.displaySummary(clusterType, clusterName, version, topology);
            
            if (!prompt.promptForConfirmation("Proceed with cluster creation?", true)) {
                System.out.println("Cluster creation cancelled.");
                System.exit(0);
            }
        }
        
        return spec;
    }
    
    private AtlasClusterSpec createAtlasSpec(String clusterName, String version, 
                                           ConfigManager configManager, InteractivePrompt prompt, boolean interactive) {
        AtlasClusterSpec spec = new AtlasClusterSpec(clusterName, version);
        
        // Get or select Atlas profile
        AtlasProfile profile = getAtlasProfile(configManager, prompt, interactive);
        
        // Set API credentials from profile
        spec.setApiPublicKey(profile.getApiPublicKey());
        spec.setApiPrivateKey(profile.getApiPrivateKey());
        
        // Get or select Atlas project
        AtlasProject selectedProject = getAtlasProject(profile, prompt, interactive);
        spec.setProjectId(selectedProject.getId());
        
        // Cloud configuration - use profile defaults or prompt
        String cloudProvider = profile.getDefaultCloudProvider();
        String region = profile.getDefaultRegion();
        String size = instanceSize != null ? instanceSize : profile.getDefaultInstanceSize();
        
        if (interactive) {
            cloudProvider = prompt.promptForCloudProvider();
            region = prompt.promptForRegion();
            if (instanceSize == null) {
                size = prompt.promptForInstanceSize();
            }
            
            // Update profile with user preferences
            profile.setDefaultCloudProvider(cloudProvider);
            profile.setDefaultRegion(region);
            profile.setDefaultInstanceSize(size);
            configManager.updateAtlasProfile(profile);
        }
        
        spec.setCloudProvider(cloudProvider);
        spec.setRegion(region);
        spec.setInstanceSize(size);
        
        // Topology
        if (interactive) {
            String topology = prompt.promptForTopology(false);
            if ("sharded".equals(topology)) {
                spec.setTopology(AtlasClusterSpec.ClusterTopology.SHARDED);
            }
        }
        
        // Wait for ready configuration
        spec.setWaitForReady(configManager.isWaitForClusterReady());
        
        return spec;
    }
    
    private AtlasProfile getAtlasProfile(ConfigManager configManager, InteractivePrompt prompt, boolean interactive) {
        // Check if specific profile requested
        if (profileName != null) {
            AtlasProfile profile = configManager.getAtlasProfile(profileName);
            if (profile == null) {
                throw new IllegalArgumentException("Atlas profile '" + profileName + "' does not exist. Use 'config profile list' to see available profiles.");
            }
            return profile;
        }
        
        // Interactive mode - let user select or create profile
        if (interactive) {
            return prompt.promptForAtlasProfile();
        }
        
        // Non-interactive - use default profile
        AtlasProfile defaultProfile = configManager.getDefaultAtlasProfile();
        if (defaultProfile == null) {
            throw new IllegalArgumentException("No Atlas profiles configured. Use 'config profile add' to create one or enable interactive mode.");
        }
        
        return defaultProfile;
    }
    
    private AtlasProject getAtlasProject(AtlasProfile profile, InteractivePrompt prompt, boolean interactive) {
        // Check if specific project ID provided via command line
        if (projectId != null) {
            return new AtlasProject(projectId, "Command Line");
        }
        
        // Interactive mode - fetch and display real projects
        if (interactive) {
            return prompt.promptForAtlasProject(profile);
        }
        
        // Non-interactive - use profile's default project
        String defaultProjectId = profile.getDefaultProjectId();
        if (defaultProjectId == null) {
            throw new IllegalArgumentException("No default project configured for profile '" + profile.getName() + "'. Use --project-id option or enable interactive mode.");
        }
        
        String projectName = profile.getDefaultProjectName();
        return new AtlasProject(defaultProjectId, projectName != null ? projectName : "Default");
    }
    
    private LocalClusterSpec createLocalSpec(String clusterName, String version,
                                           ConfigManager configManager, InteractivePrompt prompt, boolean interactive) {
        LocalClusterSpec spec = new LocalClusterSpec(clusterName, version);
        
        // Port
        int clusterPort = port != 27017 ? port : 27017;
        if (interactive && port == 27017) {
            clusterPort = prompt.promptForPort(27017);
        }
        spec.setPort(clusterPort);
        
        // Topology
        if (interactive) {
            String topology = prompt.promptForTopology(true);
            switch (topology) {
                case "replica-set":
                    spec.setTopology(LocalClusterSpec.LocalTopology.REPLICA_SET);
                    spec.setReplicaSetSize(prompt.promptForReplicaSetSize());
                    break;
                case "sharded":
                    spec.setTopology(LocalClusterSpec.LocalTopology.SHARDED);
                    break;
                default:
                    spec.setTopology(LocalClusterSpec.LocalTopology.STANDALONE);
            }
        } else if (replicaSetSize != 3) {
            spec.setReplicaSetSize(replicaSetSize);
        }
        
        // Data and log paths
        String dataPath = configManager.getConfig().getDefaultDataPath();
        String logPath = configManager.getConfig().getDefaultLogPath();
        
        if (interactive) {
            boolean useCustomPaths = prompt.promptForConfirmation("Use custom data/log paths?", false);
            if (useCustomPaths) {
                dataPath = prompt.promptForInput("Data path", dataPath);
                logPath = prompt.promptForInput("Log path", logPath);
            }
        }
        
        spec.setDataPath(dataPath);
        spec.setLogPath(logPath);
        
        return spec;
    }
    
    private boolean hasMinimalOptions() {
        return name == null || type == null;
    }
}