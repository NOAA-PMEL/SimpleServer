package gnp.ws;

/*
### 3. How Keycloak Fits Together

Now that your Java application is safely talking to Keycloak, you push the Login.gov complexity into the Keycloak administrator console:

1. **Your App's Client:** In Keycloak, you create a standard client for your Java app. This generates the `CLIENT_ID` and `CLIENT_SECRET` you use in the Java code above.
2. **The Login.gov Identity Provider:** In Keycloak's "Identity Providers" menu, you add an **OpenID Connect v1.0** provider.
3. **The Bridge:** This is where you configure Login.gov's strict requirements. You upload your RSA private key directly into Keycloak's Identity Provider settings, configure the `private_key_jwt` authentication, and set the `acr_values`.

When a user visits your app, the Java filter redirects them to Keycloak. Keycloak displays a login screen (which you can configure to immediately redirect to Login.gov). Login.gov authenticates the user and sends a complex token back to Keycloak. Keycloak translates this, logs the user into its own system, and hands your Java app a standard, simple OIDC token.
*/
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import org.pac4j.core.config.Config;
import org.pac4j.jee.filter.CallbackFilter;
import org.pac4j.jee.filter.SecurityFilter;
import org.pac4j.jee.http.adapter.JEEHttpActionAdapter;
import org.pac4j.oidc.client.KeycloakOidcClient;
import org.pac4j.oidc.config.KeycloakOidcConfiguration;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.Map;

import static gnp.ws.Details.*;


//@WebFilter("/*")
public class KeycloakAuthFilter implements Filter {

//    private SecurityFilter securityFilter;
//    private CallbackFilter callbackFilter;

    boolean disableSslVerification = true;
    
    private static Map<String, KeycloakOidcClient> keycloakClientsMap = new HashMap<>();
    private static Map<String, CallbackFilter> keycloakCallbackFilterMap = new HashMap<>();
    private static Map<String, SecurityFilter> keycloakSecurityFilterMap = new HashMap<>();
    
    private static void addNewClient(FilterConfig filterConfig, String clientId, String secret) 
    	throws ServletException 
    {
        var oidcConfig = new KeycloakOidcConfiguration();
        oidcConfig.setBaseUri(KEYCLOAK_BASE_URI);
        oidcConfig.setRealm(KEYCLOAK_REALM);
//        oidcConfig.setScope(clientId.toLowerCase());  // doesn't work.
        oidcConfig.setClientId(clientId);
        oidcConfig.setSecret(secret);
        oidcConfig.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        
        var keycloakClient = new KeycloakOidcClient(oidcConfig);
        keycloakClient.setName(KEYCLOAK_CLIENT_NAME);
        keycloakClient.setCallbackUrl(CALLBACK_URL); 

//        System.out.println("KeycloakAuthFilter CALLBACK: " + CALLBACK_URL);
        var config = new Config(keycloakClient);
        config.setHttpActionAdapter(JEEHttpActionAdapter.INSTANCE);

        SecurityFilter sf = new SecurityFilter(config, KEYCLOAK_CLIENT_NAME);
        sf.init(filterConfig);

        CallbackFilter cf = new CallbackFilter(config);
        cf.setDefaultUrl(SERVLET_CONTEXT+SERVICE_PATH); 
        cf.init(filterConfig);
        
        keycloakClientsMap.put(clientId, keycloakClient);
        keycloakSecurityFilterMap.put(clientId, sf);
        keycloakCallbackFilterMap.put(clientId, cf);
    }
    	
    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        System.out.println("KeycloakAuthFilter init()");
        if ( disableSslVerification ) {
            System.out.println("*** WARNING: Disabling SSL Certificate Verification for testing.");
            disableSslVerification();
        }

        addNewClient(filterConfig, SDIS_CLIENT_ID, SDIS_CLIENT_SECRET);
        addNewClient(filterConfig, UWAPPS_CLIENT_ID, UWAPPS_CLIENT_SECRET);
        
        /*
        var oidcConfig = new KeycloakOidcConfiguration();
        oidcConfig.setBaseUri(KEYCLOAK_BASE_URI);
        oidcConfig.setRealm(KEYCLOAK_REALM);
        oidcConfig.setClientId(CLIENT_ID);
        oidcConfig.setSecret(CLIENT_SECRET);
        oidcConfig.setClientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        
        var keycloakClient = new KeycloakOidcClient(oidcConfig);
        keycloakClient.setName(KEYCLOAK_CLIENT_NAME);
        keycloakClient.setCallbackUrl(CALLBACK_URL); 

        System.out.println("KeycloakAuthFilter CALLBACK: " + CALLBACK_URL);
        var config = new Config(keycloakClient);
        config.setHttpActionAdapter(JEEHttpActionAdapter.INSTANCE);

        this.securityFilter = new SecurityFilter(config, KEYCLOAK_CLIENT_NAME);
        this.securityFilter.init(filterConfig);

        this.callbackFilter = new CallbackFilter(config);
        this.callbackFilter.setDefaultUrl(SERVLET_CONTEXT+SERVICE_PATH); 
        this.callbackFilter.init(filterConfig);
        */
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        var req = (HttpServletRequest) request;
        var resp = (HttpServletResponse) response;
        var path = req.getRequestURI().substring(req.getContextPath().length());

        String client = "SDIS";
        
        System.out.println("KeycloakAuthFilter doFilter:"+ path);
        SimpleServlet.dumpRequestHeaders(req, null);
        
        SecurityFilter securityFilter = keycloakSecurityFilterMap.get(client);
        
//        if (CALLBACK_PATH.equals(path)) {
        if ( path.contains(CALLBACK_PATH)) {
//        	int idx1 = path.indexOf(CALLBACK_PATH);
//        	int idx2 = path.indexOf('/', idx1+1);
//            String client = idx2 > 0 && idx2 < path.length() ?
//            		path.substring(idx2, path.in)
            keycloakCallbackFilterMap.get(client).doFilter(req, resp, chain);
            return;
        } else if ( path.startsWith(SimpleServlet.SERVICE_PATH)) {
        } else if ( "".equals(path) || "/".equals(path)) {
        	System.out.println("AuthFilter skipping through");
        }

        securityFilter.doFilter(req, resp, chain);
    }

    @Override
    public void destroy() {
        for (SecurityFilter sf : keycloakSecurityFilterMap.values()) {
            sf.destroy();
        }
        for (CallbackFilter cf : keycloakCallbackFilterMap.values()) {
            cf.destroy();
        }
//        if (securityFilter != null) securityFilter.destroy();
//        if (callbackFilter != null) callbackFilter.destroy();
    }

    private void disableSslVerification() {
        try {
            TrustManager[] trustAllCerts = new TrustManager[] {
                new X509TrustManager() {
                    public X509Certificate[] getAcceptedIssuers() { return null; }
                    public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                    public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                }
            };
            var sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAllCerts, new SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);
        } catch (Exception e) {
            System.err.println("Failed to bypass SSL verification: " + e.getMessage());
        }
    }
}