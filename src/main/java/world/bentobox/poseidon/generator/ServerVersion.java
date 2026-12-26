package world.bentobox.poseidon.generator;

/**
 * Compares Minecraft versions as the server reports them.
 */
final class ServerVersion {

    private ServerVersion() {
        // Utility class
    }

    /**
     * @param version Bukkit version, such as 1.21.5-R0.1-SNAPSHOT or 26.4.1.build.90-beta
     * @param major   first number of the wanted version
     * @param minor   second number of the wanted version
     * @return true if the server's version is the wanted one or later. False if it cannot be read.
     */
    static boolean isAtLeast(String version, int major, int minor) {
        String[] parts = version.split("[^0-9]+");
        if (parts.length < 2 || parts[0].isEmpty()) {
            return false;
        }
        int serverMajor = Integer.parseInt(parts[0]);
        return serverMajor > major || (serverMajor == major && Integer.parseInt(parts[1]) >= minor);
    }
}
