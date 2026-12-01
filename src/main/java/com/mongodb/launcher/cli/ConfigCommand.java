package com.mongodb.launcher.cli;

import com.mongodb.launcher.config.AtlasProfile;
import com.mongodb.launcher.config.ConfigManager;
import com.mongodb.launcher.config.UserConfig;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.Map;
import java.util.concurrent.Callable;

@Command(
    name = "config",
    description = "Manage MongoLauncher configuration",
    subcommands = {
        ConfigCommand.ShowCommand.class,
        ConfigCommand.SetCommand.class,
        ConfigCommand.GetCommand.class,
        ConfigCommand.UnsetCommand.class,
        ConfigCommand.ResetCommand.class,
        ConfigCommand.SetApiKeyCommand.class,
        ConfigCommand.ProfileCommand.class
    }
)
public class ConfigCommand implements Callable<Integer> {
    
    @Override
    public Integer call() throws Exception {
        ConfigManager configManager = new ConfigManager();
        
        System.out.println("MongoLauncher Configuration");
        System.out.println("Commands:");
        System.out.println("  show       - Show all configuration settings");
        System.out.println("  set        - Set a configuration value");
        System.out.println("  get        - Get a configuration value");
        System.out.println("  unset      - Remove a configuration setting");
        System.out.println("  reset      - Reset to default configuration");
        System.out.println("  set-api-key - Set Atlas API credentials (legacy)");
        System.out.println("  profile    - Manage Atlas profiles");
        System.out.println();
        System.out.println("Configuration file: " + configManager.getConfigFile());
        
        return 0;
    }
    
    @Command(name = "show", description = "Show all configuration settings")
    static class ShowCommand implements Callable<Integer> {
        
        @Override
        public Integer call() throws Exception {
            ConfigManager configManager = new ConfigManager();
            UserConfig config = configManager.getConfig();
            
            System.out.println("MongoLauncher Configuration");
            System.out.println("════════════════════════════");
            System.out.println();
            
            System.out.println("General Settings:");
            System.out.printf("  defaultMongoVersion:    %s%n", config.getDefaultMongoVersion());
            System.out.printf("  interactiveMode:        %s%n", config.isInteractiveMode());
            System.out.printf("  defaultDataPath:        %s%n", config.getDefaultDataPath());
            System.out.printf("  defaultLogPath:         %s%n", config.getDefaultLogPath());
            System.out.println();
            
            System.out.println("Atlas Settings:");
            System.out.printf("  defaultAtlasProjectId:  %s%n", 
                config.getDefaultAtlasProjectId() != null ? config.getDefaultAtlasProjectId() : "(legacy - use profiles)");
            System.out.printf("  defaultAtlasProfile:    %s%n", 
                config.getDefaultAtlasProfile() != null ? config.getDefaultAtlasProfile() : "(not set)");
            System.out.printf("  atlasProfiles:          %d configured%n", config.getAtlasProfiles().size());
            System.out.printf("  waitForClusterReady:    %s%n", config.isWaitForClusterReady());
            System.out.printf("  clusterTimeoutSeconds:  %s%n", config.getClusterTimeoutSeconds());
            
            // Show legacy credentials if they exist
            if (config.getApiPublicKey() != null) {
                System.out.println();
                System.out.println("Legacy Credentials (will be migrated to profiles):");
                System.out.printf("  apiPublicKey:           %s%n", "***configured***");
                System.out.printf("  apiPrivateKey:          %s%n", "***configured***");
            }
            System.out.println();
            
            Map<String, String> customProps = config.getCustomProperties();
            if (!customProps.isEmpty()) {
                System.out.println("Custom Properties:");
                customProps.forEach((key, value) -> 
                    System.out.printf("  %s: %s%n", key, value));
                System.out.println();
            }
            
            System.out.println("Configuration Location:");
            System.out.printf("  Directory: %s%n", configManager.getConfigDirectory());
            System.out.printf("  File:      %s%n", configManager.getConfigFile());
            
            return 0;
        }
    }
    
    @Command(name = "set", description = "Set a configuration value")
    static class SetCommand implements Callable<Integer> {
        
        @Parameters(index = "0", description = "Configuration key")
        private String key;
        
        @Parameters(index = "1", description = "Configuration value")
        private String value;
        
        @Override
        public Integer call() throws Exception {
            ConfigManager configManager = new ConfigManager();
            UserConfig config = configManager.getConfig();
            
            switch (key.toLowerCase()) {
                case "defaultmongoversion":
                    config.setDefaultMongoVersion(value);
                    break;
                case "interactivemode":
                    config.setInteractiveMode(Boolean.parseBoolean(value));
                    break;
                case "defaultdatapath":
                    config.setDefaultDataPath(value);
                    break;
                case "defaultlogpath":
                    config.setDefaultLogPath(value);
                    break;
                case "defaultatlasprojectid":
                    config.setDefaultAtlasProjectId(value);
                    break;
                case "defaultinstancesize":
                    config.setDefaultInstanceSize(value);
                    break;
                case "defaultregion":
                    config.setDefaultRegion(value);
                    break;
                case "defaultcloudprovider":
                    config.setDefaultCloudProvider(value);
                    break;
                case "waitforclusterready":
                    config.setWaitForClusterReady(Boolean.parseBoolean(value));
                    break;
                case "clustertimeoutseconds":
                    config.setClusterTimeoutSeconds(Integer.parseInt(value));
                    break;
                default:
                    configManager.setCustomProperty(key, value);
                    break;
            }
            
            configManager.saveConfig();
            System.out.printf("Set %s = %s%n", key, value);
            
            return 0;
        }
    }
    
    @Command(name = "get", description = "Get a configuration value")
    static class GetCommand implements Callable<Integer> {
        
        @Parameters(index = "0", description = "Configuration key")
        private String key;
        
        @Override
        public Integer call() throws Exception {
            ConfigManager configManager = new ConfigManager();
            UserConfig config = configManager.getConfig();
            
            String value = switch (key.toLowerCase()) {
                case "defaultmongoversion" -> config.getDefaultMongoVersion();
                case "interactivemode" -> String.valueOf(config.isInteractiveMode());
                case "defaultdatapath" -> config.getDefaultDataPath();
                case "defaultlogpath" -> config.getDefaultLogPath();
                case "defaultatlasprojectid" -> config.getDefaultAtlasProjectId();
                case "defaultinstancesize" -> config.getDefaultInstanceSize();
                case "defaultregion" -> config.getDefaultRegion();
                case "defaultcloudprovider" -> config.getDefaultCloudProvider();
                case "waitforclusterready" -> String.valueOf(config.isWaitForClusterReady());
                case "clustertimeoutseconds" -> String.valueOf(config.getClusterTimeoutSeconds());
                default -> configManager.getCustomProperty(key);
            };
            
            if (value != null) {
                System.out.println(value);
            } else {
                System.err.println("Configuration key '" + key + "' not found");
                return 1;
            }
            
            return 0;
        }
    }
    
    @Command(name = "unset", description = "Remove a configuration setting")
    static class UnsetCommand implements Callable<Integer> {
        
        @Parameters(index = "0", description = "Configuration key")
        private String key;
        
        @Override
        public Integer call() throws Exception {
            ConfigManager configManager = new ConfigManager();
            UserConfig config = configManager.getConfig();
            
            switch (key.toLowerCase()) {
                case "defaultatlasprojectid":
                    config.setDefaultAtlasProjectId(null);
                    configManager.saveConfig();
                    break;
                case "apipublickey":
                    config.setApiPublicKey(null);
                    configManager.saveConfig();
                    break;
                case "apiprivatekey":
                    config.setApiPrivateKey(null);
                    configManager.saveConfig();
                    break;
                default:
                    configManager.removeCustomProperty(key);
                    break;
            }
            
            System.out.printf("Unset %s%n", key);
            return 0;
        }
    }
    
    @Command(name = "reset", description = "Reset to default configuration")
    static class ResetCommand implements Callable<Integer> {
        
        @Option(names = {"-f", "--force"}, description = "Force reset without confirmation")
        private boolean force;
        
        @Override
        public Integer call() throws Exception {
            if (!force) {
                System.out.print("This will reset all configuration to defaults. Continue? [y/N]: ");
                String input = System.console() != null ? 
                    System.console().readLine() : 
                    new java.util.Scanner(System.in).nextLine();
                
                if (!input.toLowerCase().startsWith("y")) {
                    System.out.println("Reset cancelled");
                    return 0;
                }
            }
            
            ConfigManager configManager = new ConfigManager();
            // Delete and recreate config
            configManager.getConfigFile().toFile().delete();
            configManager = new ConfigManager();
            
            System.out.println("Configuration reset to defaults");
            return 0;
        }
    }
    
    @Command(name = "set-api-key", description = "Set Atlas API credentials")
    static class SetApiKeyCommand implements Callable<Integer> {
        
        @Parameters(index = "0", description = "Atlas API public key")
        private String publicKey;
        
        @Parameters(index = "1", description = "Atlas API private key")
        private String privateKey;
        
        @Override
        public Integer call() throws Exception {
            ConfigManager configManager = new ConfigManager();
            
            configManager.setApiCredentials(publicKey, privateKey);
            
            System.out.println("Atlas API credentials configured successfully");
            System.out.println("Note: Credentials are stored securely in your config file");
            
            return 0;
        }
    }
    
    @Command(
        name = "profile",
        description = "Manage Atlas profiles",
        subcommands = {
            ProfileCommand.ListCommand.class,
            ProfileCommand.AddCommand.class,
            ProfileCommand.RemoveCommand.class,
            ProfileCommand.ShowCommand.class,
            ProfileCommand.SetDefaultCommand.class
        }
    )
    static class ProfileCommand implements Callable<Integer> {
        
        @Override
        public Integer call() throws Exception {
            System.out.println("Atlas Profile Management");
            System.out.println("Commands:");
            System.out.println("  list        - List all Atlas profiles");
            System.out.println("  add         - Add a new Atlas profile");
            System.out.println("  remove      - Remove an Atlas profile");
            System.out.println("  show        - Show profile details");
            System.out.println("  set-default - Set default profile");
            
            return 0;
        }
        
        @Command(name = "list", description = "List all Atlas profiles")
        static class ListCommand implements Callable<Integer> {
            
            @Override
            public Integer call() throws Exception {
                ConfigManager configManager = new ConfigManager();
                Map<String, AtlasProfile> profiles = configManager.getAllAtlasProfiles();
                String defaultProfile = configManager.getDefaultAtlasProfileName();
                
                if (profiles.isEmpty()) {
                    System.out.println("No Atlas profiles configured.");
                    System.out.println("Use 'config profile add' to create your first profile.");
                    return 0;
                }
                
                System.out.println("Atlas Profiles:");
                System.out.println("═══════════════");
                
                for (AtlasProfile profile : profiles.values()) {
                    String marker = profile.getName().equals(defaultProfile) ? " (default)" : "";
                    System.out.printf("  %s%s%n", profile.getName(), marker);
                    System.out.printf("    API Key: %s%n", 
                        profile.hasValidCredentials() ? "***configured***" : "(not set)");
                    System.out.printf("    Default Project: %s%n", 
                        profile.getDefaultProjectName() != null ? 
                            profile.getDefaultProjectName() + " (" + profile.getDefaultProjectId() + ")" : 
                            "(not set)");
                    System.out.printf("    Recent Projects: %d%n", profile.getRecentProjects().size());
                    System.out.println();
                }
                
                return 0;
            }
        }
        
        @Command(name = "add", description = "Add a new Atlas profile")
        static class AddCommand implements Callable<Integer> {
            
            @Parameters(index = "0", description = "Profile name")
            private String profileName;
            
            @Parameters(index = "1", description = "Atlas API public key")
            private String publicKey;
            
            @Parameters(index = "2", description = "Atlas API private key")
            private String privateKey;
            
            @Override
            public Integer call() throws Exception {
                ConfigManager configManager = new ConfigManager();
                
                if (configManager.getAtlasProfile(profileName) != null) {
                    System.err.println("Profile '" + profileName + "' already exists. Use 'config profile remove' first.");
                    return 1;
                }
                
                AtlasProfile profile = configManager.createOrUpdateAtlasProfile(profileName, publicKey, privateKey);
                
                System.out.printf("Added Atlas profile: %s%n", profileName);
                if (!configManager.hasAtlasProfiles() || configManager.getAllAtlasProfiles().size() == 1) {
                    System.out.printf("Set as default profile.%n");
                }
                
                return 0;
            }
        }
        
        @Command(name = "remove", description = "Remove an Atlas profile")
        static class RemoveCommand implements Callable<Integer> {
            
            @Parameters(index = "0", description = "Profile name")
            private String profileName;
            
            @Option(names = {"-f", "--force"}, description = "Force removal without confirmation")
            private boolean force;
            
            @Override
            public Integer call() throws Exception {
                ConfigManager configManager = new ConfigManager();
                
                if (configManager.getAtlasProfile(profileName) == null) {
                    System.err.println("Profile '" + profileName + "' does not exist.");
                    return 1;
                }
                
                if (!force) {
                    System.out.printf("Remove Atlas profile '%s'? [y/N]: ", profileName);
                    String input = System.console() != null ? 
                        System.console().readLine() : 
                        new java.util.Scanner(System.in).nextLine();
                    
                    if (!input.toLowerCase().startsWith("y")) {
                        System.out.println("Removal cancelled");
                        return 0;
                    }
                }
                
                configManager.removeAtlasProfile(profileName);
                System.out.printf("Removed Atlas profile: %s%n", profileName);
                
                return 0;
            }
        }
        
        @Command(name = "show", description = "Show profile details")
        static class ShowCommand implements Callable<Integer> {
            
            @Parameters(index = "0", description = "Profile name")
            private String profileName;
            
            @Override
            public Integer call() throws Exception {
                ConfigManager configManager = new ConfigManager();
                AtlasProfile profile = configManager.getAtlasProfile(profileName);
                
                if (profile == null) {
                    System.err.println("Profile '" + profileName + "' does not exist.");
                    return 1;
                }
                
                boolean isDefault = profileName.equals(configManager.getDefaultAtlasProfileName());
                
                System.out.printf("Atlas Profile: %s%s%n", profileName, isDefault ? " (default)" : "");
                System.out.println("═══════════════════════");
                System.out.printf("API Credentials: %s%n", 
                    profile.hasValidCredentials() ? "configured" : "not set");
                System.out.printf("Default Project: %s%n", 
                    profile.getDefaultProjectName() != null ? 
                        profile.getDefaultProjectName() + " (" + profile.getDefaultProjectId() + ")" : 
                        "not set");
                System.out.printf("Default Cloud Provider: %s%n", profile.getDefaultCloudProvider());
                System.out.printf("Default Region: %s%n", profile.getDefaultRegion());
                System.out.printf("Default Instance Size: %s%n", profile.getDefaultInstanceSize());
                
                if (!profile.getRecentProjects().isEmpty()) {
                    System.out.println();
                    System.out.println("Recent Projects:");
                    for (int i = 0; i < Math.min(profile.getRecentProjects().size(), 10); i++) {
                        AtlasProfile.AtlasProject project = profile.getRecentProjects().get(i);
                        System.out.printf("  %d) %s%n", i + 1, project);
                    }
                }
                
                return 0;
            }
        }
        
        @Command(name = "set-default", description = "Set default profile")
        static class SetDefaultCommand implements Callable<Integer> {
            
            @Parameters(index = "0", description = "Profile name")
            private String profileName;
            
            @Override
            public Integer call() throws Exception {
                ConfigManager configManager = new ConfigManager();
                
                try {
                    configManager.setDefaultAtlasProfile(profileName);
                    System.out.printf("Set default Atlas profile: %s%n", profileName);
                    return 0;
                } catch (IllegalArgumentException e) {
                    System.err.println(e.getMessage());
                    return 1;
                }
            }
        }
    }
}