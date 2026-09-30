package gnp.ws;

import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;

import static gnp.ws.Details.*;

/*
### How to use this for testing

When you run this `main` method, Tomcat starts up in less than a second.

1. If you navigate to `http://localhost:8080/myapp/api/test`, you will hit both the filter and the servlet.
2. Because the filter is mapped to `/*` inside the `/myapp` context, it intercepts everything under that context.
3. If you want to change the routing, simply modify the `ctx.addServletMappingDecoded()` or the `addURLPattern()` arguments and re-run.
*/

public class EmbeddedTomcatServer {

    public static final String HOST_BASE = "http://localhost:8080";
    public static final String SERVLET_CONTEXT = "/simpleserver";
    private static final String APP_METHOD_PATH = "/*"; //"/test/api";
    
    public static void main(String[] args) throws Exception {
        // 1. Initialize Tomcat on port 8080
        var tomcat = new Tomcat();
        tomcat.setPort(8080);
        tomcat.getConnector(); // Forces creation of the default HTTP connector

        // 2. Define the Context Path (The base URL for your app)
        String contextPath = SERVLET_CONTEXT;
        String docBase = new File(".").getAbsolutePath(); // Use current working directory as base
        Context ctx = tomcat.addContext(contextPath, docBase);

        registerFilter(ctx, "KeycloakFilter", new KeycloakAuthFilter(), "/*");
        // 3. Register the Servlet and map it to a path
        Tomcat.addServlet(ctx, "simpleservlet", new SimpleServlet());
        ctx.addServletMappingDecoded(APP_METHOD_PATH, "simpleservlet");
        ctx.addServletMappingDecoded(Details.CALLBACK_PATH, "simpleservlet");

        // 4. Register the Filter and map it to intercept specific paths
         registerFilter(ctx, "loginfilter", new KeycloakAuthFilter(), "/*");

        // 5. Start the server and block the main thread
        System.out.println("Starting embedded Tomcat container...");
        System.out.println("Test URL: http://localhost:8080" + contextPath + "/api/test");
        tomcat.start();
        tomcat.getServer().await();
    }

    /**
     * Helper method to programmatically register a Filter in Embedded Tomcat.
     */
    private static void registerFilter(Context ctx, String filterName, Filter filter, String urlPattern) {
        // Define the filter
        var filterDef = new FilterDef();
        filterDef.setFilterName(filterName);
        filterDef.setFilter(filter);
        ctx.addFilterDef(filterDef);

        // Map the filter to a URL pattern
        var filterMap = new FilterMap();
        filterMap.setFilterName(filterName);
        filterMap.addURLPattern(urlPattern);
        ctx.addFilterMap(filterMap);
    }

    // --- Sample Servlet ---
    public static class TestServlet extends HttpServlet {
        @Override
        protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
            resp.setContentType("text/plain");
            resp.getWriter().write("Servlet reached successfully at path: " + req.getRequestURI());
        }
    }

    // --- Sample Filter ---
    public static class DemoFilter implements Filter {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) 
                throws IOException, ServletException {
            
            var req = (HttpServletRequest) request;
            System.out.println("[Filter Executed] Intercepted request to: " + req.getRequestURI());
            
            // Add a custom header to prove the filter ran
            var resp = (HttpServletResponse) response;
            resp.setHeader("X-Test-Filter", "Passed");

            // Continue the request chain
            chain.doFilter(request, response);
        }
    }
}

