package com.mongodb.launcher.config;

import com.mongodb.atlas.api.clients.AtlasApiBase;
import com.mongodb.atlas.api.clients.AtlasClustersClient;
import com.mongodb.launcher.config.AtlasProfile.AtlasProject;
import com.mongodb.launcher.version.MongoVersion;
import com.mongodb.launcher.version.MongoVersionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Console;
import java.util.*;
import java.util.stream.Collectors;

public class InteractivePrompt {
    
    private static final Logger logger = LoggerFactory.getLogger(InteractivePrompt.class);
    
    private final Scanner scanner;
    private final Console console;
    private final ConfigManager configManager;
    
    public InteractivePrompt(ConfigManager configManager) {
        this.configManager = configManager;
        this.console = System.console();
        this.scanner = new Scanner(System.in);
    }
    
    public String promptForInput(String message, String defaultValue) {
        String prompt = defaultValue != null ? 
            String.format("%s [%s]: ", message, defaultValue) : 
            String.format("%s: ", message);
        
        System.out.print(prompt);
        String input = scanner.nextLine().trim();
        
        if (input.isEmpty() && defaultValue != null) {
            return defaultValue;
        }
        
        return input.isEmpty() ? null : input;
    }
    
    public String promptForPassword(String message) {
        if (console != null) {
            char[] password = console.readPassword("%s: ", message);
            return password != null ? new String(password) : null;
        } else {
            // Fallback for IDEs or environments without console
            System.out.print(message + ": ");
            return scanner.nextLine();
        }
    }
    
    public boolean promptForConfirmation(String message, boolean defaultValue) {
        String defaultStr = defaultValue ? "Y/n" : "y/N";
        System.out.printf("%s [%s]: ", message, defaultStr);
        
        String input = scanner.nextLine().trim().toLowerCase();
        
        if (input.isEmpty()) {
            return defaultValue;
        }
        
        return input.startsWith("y") || input.equals("true");
    }
    
    public String promptForChoice(String message, String[] choices, String defaultChoice) {
        System.out.println(message);
        for (int i = 0; i < choices.length; i++) {
            String marker = choices[i].equals(defaultChoice) ? " (default)" : "";
            System.out.printf("  %d) %s%s%n", i + 1, choices[i], marker);
        }
        
        System.out.print("Choose [1]: ");
        String input = scanner.nextLine().trim();
        
        if (input.isEmpty()) {
            return defaultChoice;
        }
        
        try {
            int choice = Integer.parseInt(input);
            if (choice >= 1 && choice <= choices.length) {
                return choices[choice - 1];
            }
        } catch (NumberFormatException e) {
            // Try to match by string
            for (String choice : choices) {
                if (choice.toLowerCase().startsWith(input.toLowerCase())) {
                    return choice;
                }
            }
        }
        
        System.out.println("Invalid choice, using default: " + defaultChoice);
        return defaultChoice;
    }
    
    public String promptForMongoVersion() {
        try {
            MongoVersionManager versionManager = new MongoVersionManager();
            List<MongoVersion> installed = versionManager.getInstalledVersions();
            
            if (!installed.isEmpty()) {
                System.out.println("Available installed MongoDB versions:");
                for (int i = 0; i < Math.min(installed.size(), 10); i++) {
                    MongoVersion version = installed.get(i);
                    System.out.printf("  %d) %s%n", i + 1, version.getVersion());
                }
                
                if (installed.size() > 10) {
                    System.out.printf("  ... and %d more%n", installed.size() - 10);
                }
                
                String defaultVersion = configManager.getDefaultMongoVersion();
                String choice = promptForInput("Enter MongoDB version", defaultVersion);
                
                // Validate if it's a version number or choice number
                try {
                    int choiceNum = Integer.parseInt(choice);
                    if (choiceNum >= 1 && choiceNum <= installed.size()) {
                        return installed.get(choiceNum - 1).getVersion();
                    }
                } catch (NumberFormatException e) {
                    // It's a version string, return as-is
                }
                
                return choice;
            }
        } catch (Exception e) {
            // Fall back to simple prompt
        }
        
        return promptForInput("MongoDB version", configManager.getDefaultMongoVersion());
    }
    
    public String promptForClusterName(String suggestedName) {
        String defaultName = suggestedName != null ? suggestedName : "test-cluster";
        return promptForInput("Cluster name", defaultName);
    }
    
    public String promptForClusterType() {
        String[] types = {"local", "atlas"};
        return promptForChoice("Cluster type:", types, "local");
    }
    
    public String promptForTopology(boolean isLocal) {
        if (isLocal) {
            String[] topologies = {"standalone", "replica-set", "sharded"};
            return promptForChoice("Cluster topology:", topologies, "standalone");
        } else {
            String[] topologies = {"replica-set", "sharded"};
            return promptForChoice("Cluster topology:", topologies, "replica-set");
        }
    }
    
    public int promptForPort(int defaultPort) {
        String input = promptForInput("Port", String.valueOf(defaultPort));
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException e) {
            System.out.println("Invalid port, using default: " + defaultPort);
            return defaultPort;
        }
    }
    
    public int promptForReplicaSetSize() {
        String input = promptForInput("Replica set size", "3");
        try {
            int size = Integer.parseInt(input);
            return Math.max(1, Math.min(50, size)); // Reasonable bounds
        } catch (NumberFormatException e) {
            System.out.println("Invalid size, using default: 3");
            return 3;
        }
    }
    
    public void displayWelcomeMessage() {
        System.out.println("┌─────────────────────────────────────────────┐");
        System.out.println("│          MongoLauncher Interactive         │");
        System.out.println("│     MongoDB Cluster Management Tool        │");
        System.out.println("└─────────────────────────────────────────────┘");
        System.out.println();
        System.out.println("Let's set up your MongoDB cluster...");
        System.out.println();
    }
    
    public String promptForApiPublicKey() {
        return promptForInput("Atlas API Public Key", null);
    }
    
    public String promptForApiPrivateKey() {
        return promptForPassword("Atlas API Private Key");
    }
    
    public String promptForCloudProvider() {
        String[] providers = {"AWS", "GCP", "AZURE"};
        return promptForChoice("Cloud Provider:", providers, "AWS");
    }
    
    public String promptForRegion() {
        String[] regions = {"US_EAST_1", "US_WEST_2", "EU_WEST_1", "AP_SOUTHEAST_1"};
        return promptForChoice("Region:", regions, "US_EAST_1");
    }
    
    public String promptForInstanceSize() {
        String[] sizes = {"M0", "M2", "M5", "M10", "M20", "M30", "M40", "M50"};
        return promptForChoice("Instance size:", sizes, "M10");
    }
    
    public AtlasProfile promptForAtlasProfile() {
        Map<String, AtlasProfile> profiles = configManager.getAllAtlasProfiles();
        
        if (profiles.isEmpty()) {
            System.out.println("No Atlas profiles configured. Let's create one:");
            return promptForNewAtlasProfile();
        }
        
        if (profiles.size() == 1) {
            AtlasProfile profile = profiles.values().iterator().next();
            System.out.printf("Using Atlas profile: %s%n", profile.getName());
            return profile;
        }
        
        // Multiple profiles - let user choose
        System.out.println("Multiple Atlas profiles available:");
        String[] profileNames = profiles.keySet().toArray(new String[0]);
        String defaultProfile = configManager.getDefaultAtlasProfileName();
        
        String selectedProfile = promptForChoice("Select Atlas profile:", profileNames, defaultProfile);
        return profiles.get(selectedProfile);
    }
    
    public AtlasProfile promptForNewAtlasProfile() {
        String profileName = promptForInput("Profile name", "default");
        String publicKey = promptForApiPublicKey();
        String privateKey = promptForApiPrivateKey();
        
        if (publicKey == null || privateKey == null) {
            throw new IllegalArgumentException("Atlas API credentials are required");
        }
        
        AtlasProfile profile = configManager.createOrUpdateAtlasProfile(profileName, publicKey, privateKey);
        System.out.printf("Created Atlas profile: %s%n", profileName);
        
        return profile;
    }
    
    public AtlasProject promptForAtlasProject(AtlasProfile profile) {
        if (!profile.hasValidCredentials()) {
            throw new IllegalArgumentException("Profile '" + profile.getName() + "' does not have valid API credentials");
        }
        
        try {
            System.out.println("Fetching your Atlas projects...");
            
            AtlasApiBase apiBase = new AtlasApiBase(profile.getApiPublicKey(), profile.getApiPrivateKey());
            AtlasClustersClient clustersClient = new AtlasClustersClient(apiBase);
            
            // Fetch all projects (pass empty set to get all)
            Map<String, String> allProjects = clustersClient.getProjects(Set.of());
            
            if (allProjects.isEmpty()) {
                System.out.println("No Atlas projects found. Please check your API credentials and permissions.");
                throw new IllegalStateException("No Atlas projects available");
            }
            
            // Combine recent projects with all available projects
            List<AtlasProject> availableProjects = allProjects.entrySet().stream()
                .map(entry -> new AtlasProject(entry.getValue(), entry.getKey()))
                .sorted(Comparator.comparing(AtlasProject::getName))
                .collect(Collectors.toList());
            
            // Show recent projects first if available
            List<AtlasProject> recentProjects = profile.getRecentProjects();
            if (!recentProjects.isEmpty()) {
                System.out.println("Recent projects:");
                for (int i = 0; i < Math.min(recentProjects.size(), 5); i++) {
                    AtlasProject recent = recentProjects.get(i);
                    // Verify project still exists in available projects
                    if (availableProjects.stream().anyMatch(p -> p.getId().equals(recent.getId()))) {
                        System.out.printf("  R%d) %s%n", i + 1, recent);
                    }
                }
                System.out.println();
            }
            
            // Show all available projects
            System.out.println("All available projects:");
            for (int i = 0; i < availableProjects.size(); i++) {
                AtlasProject project = availableProjects.get(i);
                System.out.printf("  %d) %s%n", i + 1, project);
            }
            System.out.println();
            
            // Get user selection
            AtlasProject selectedProject = null;
            while (selectedProject == null) {
                String input = promptForInput("Select project (number or R# for recent)", "1");
                
                try {
                    if (input.toLowerCase().startsWith("r")) {
                        int recentIndex = Integer.parseInt(input.substring(1)) - 1;
                        if (recentIndex >= 0 && recentIndex < recentProjects.size()) {
                            AtlasProject candidate = recentProjects.get(recentIndex);
                            // Verify project still exists
                            if (availableProjects.stream().anyMatch(p -> p.getId().equals(candidate.getId()))) {
                                selectedProject = candidate;
                            } else {
                                System.out.println("That recent project is no longer available. Please select from current projects.");
                            }
                        } else {
                            System.out.println("Invalid recent project number.");
                        }
                    } else {
                        int projectIndex = Integer.parseInt(input) - 1;
                        if (projectIndex >= 0 && projectIndex < availableProjects.size()) {
                            selectedProject = availableProjects.get(projectIndex);
                        } else {
                            System.out.println("Invalid project number.");
                        }
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Please enter a valid number.");
                }
            }
            
            // Update profile with selected project
            profile.addRecentProject(selectedProject.getId(), selectedProject.getName());
            profile.setDefaultProjectId(selectedProject.getId());
            profile.setDefaultProjectName(selectedProject.getName());
            configManager.updateAtlasProfile(profile);
            
            System.out.printf("Selected project: %s%n", selectedProject);
            return selectedProject;
            
        } catch (Exception e) {
            logger.error("Failed to fetch Atlas projects: {}", e.getMessage());
            System.err.println("Failed to fetch Atlas projects: " + e.getMessage());
            
            // Fallback to manual project ID entry
            String projectId = promptForInput("Enter Atlas Project ID manually", profile.getDefaultProjectId());
            if (projectId == null || projectId.trim().isEmpty()) {
                throw new IllegalArgumentException("Atlas project ID is required");
            }
            
            String projectName = promptForInput("Enter project name (optional)", "Manual Entry");
            return new AtlasProject(projectId, projectName);
        }
    }
    
    public void displaySummary(String clusterType, String name, String version, String topology) {
        System.out.println();
        System.out.println("Cluster Configuration Summary:");
        System.out.println("──────────────────────────────");
        System.out.printf("  Type:     %s%n", clusterType);
        System.out.printf("  Name:     %s%n", name);
        System.out.printf("  Version:  %s%n", version);
        System.out.printf("  Topology: %s%n", topology);
        System.out.println();
    }
}