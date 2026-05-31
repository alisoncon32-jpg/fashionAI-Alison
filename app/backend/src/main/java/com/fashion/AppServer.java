package com.fashion;

import com.fashion.api.FashionHttpServer;
import java.nio.file.Path;

public class AppServer {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        Path root = Path.of("").toAbsolutePath();
        FashionHttpServer server = new FashionHttpServer(port, root);
        server.start();
        System.out.println("Fashion app running at http://localhost:" + port);
    }
}
