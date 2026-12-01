package com.mongodb.launcher.cli;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.concurrent.Callable;

@Command(
    name = "stop",
    description = "Stop a running cluster"
)
public class StopCommand implements Callable<Integer> {
    
    @Option(names = {"-c", "--cluster"}, description = "Cluster name to stop")
    private String clusterName;
    
    @Override
    public Integer call() throws Exception {
        System.out.println("┌─────────────────────────────────────────────┐");
        System.out.println("│          MongoLauncher Stop               │");
        System.out.println("│          Cluster Stop Tool                │");
        System.out.println("└─────────────────────────────────────────────┘");
        System.out.println();
        
        System.out.println("ℹ️  Cluster Stop Information");
        System.out.println("═══════════════════════════════");
        System.out.println();
        System.out.println("Atlas Clusters:");
        System.out.println("──────────────");
        System.out.println("• MongoDB Atlas clusters cannot be \"stopped\" - they run continuously");
        System.out.println("• Atlas clusters are billed while they exist, regardless of usage");
        System.out.println("• To reduce costs, you need to delete the cluster entirely");
        System.out.println();
        System.out.println("Available Options:");
        System.out.println("• Use 'mongo-launcher destroy' to permanently delete a cluster");
        System.out.println("• Use 'mongo-launcher status' to check current cluster state");
        System.out.println();
        
        System.out.println("Local Clusters:");
        System.out.println("──────────────");
        System.out.println("• Local cluster stopping is not yet implemented");
        System.out.println("• You can manually stop mongod processes using:");
        System.out.println("  - killall mongod");
        System.out.println("  - ps aux | grep mongod (to find PIDs)");
        System.out.println("  - kill <PID>");
        System.out.println();
        
        System.out.println("💡 Tip: Use 'mongo-launcher list' to see all your clusters");
        
        return 0;
    }
}