package gnp.ws;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.Date;
import java.util.Enumeration;
import java.util.Optional;

import org.pac4j.core.context.CallContext;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.context.session.SessionStore;
import org.pac4j.core.profile.ProfileManager;
import org.pac4j.core.profile.UserProfile;
import org.pac4j.jee.context.JEEContext;
import org.pac4j.jee.context.JEEContextFactory;
import org.pac4j.jee.context.JEEFrameworkParameters;
import org.pac4j.jee.context.session.JEESessionStore;
import org.pac4j.jee.context.session.JEESessionStoreFactory;

import jakarta.servlet.*;
import jakarta.servlet.http.*;


/**
 * Servlet implementation class SimpleServer
 */
public class SimpleServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

    public static final String SERVICE_PATH = "service";
    
    /**
     * Default constructor. 
     */
    public SimpleServlet() {
		System.out.println("SimpleServerlet constructor.");
    }

	/**
	 * @see Servlet#init(ServletConfig)
	 */
	public void init(ServletConfig config) throws ServletException {
		System.out.println("SimpleServerlet starting up.");
	}

	/**
	 * @see HttpServlet#doGet(HttpServletRequest request, HttpServletResponse response)
	 */
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        service("GET", request, response);
	}

	/**
	 * @see HttpServlet#doPost(HttpServletRequest request, HttpServletResponse response)
	 */
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        service("POST", request, response);
	}
    
	protected void service(String method, HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		StringBuffer msgOut = new StringBuffer().append(new Date())
												.append(" SimpleServerlet "+method+"ed at: ")
												.append(request.getContextPath())
												.append("\n\t")
												.append(request.getRequestURL())
												.append("\n\t")
                                                .append("with scheme:")
												.append(request.getScheme());
		
		var path = request.getRequestURI().substring(request.getContextPath().length());
		System.out.println("simpleservlet service " + method +": "+ path );
        
		// 1. Wrap the request in pac4j's context
        JEEFrameworkParameters parameters = new JEEFrameworkParameters(request, response);
        
        WebContext webContext = JEEContextFactory.INSTANCE.newContext(parameters);
        SessionStore sessionStore =  JEESessionStoreFactory.INSTANCE.newSessionStore(parameters); 
//        CallContext callContext = new CallContext(webContext, sessionStore);
       
        // 2. Initialize the ProfileManager
        ProfileManager manager = new ProfileManager(webContext, sessionStore);
        
        // 3. Extract the profile
        if ( manager.getProfile().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        }
        /*
        .ifPresentOrElse(profile -> {
            
            // The unique identifier for the user
            String uuid = profile.getId(); 
            
            // Extract attributes (Keycloak standardizes these as strings)
            String email = (String) profile.getAttribute("email");
            String firstName = (String) profile.getAttribute("given_name");
            String lastName = (String) profile.getAttribute("family_name");

            try {
                response.setContentType("text/plain");
                PrintWriter out = response.getWriter();
                out.println("User UUID: " + uuid);
                out.println("User Email: " + email);
                out.println("User Name: " + lastName + ", " + firstName);
                out.println("Full Profile Data: " + profile.getAttributes());
            } catch (IOException e) {
                e.printStackTrace();
            }
            
        }, () -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        });
        */
//        LoggingResponseWrapper wrappedResponse = new LoggingResponseWrapper(response);
        
        response.setContentType("text/plain");
        PrintWriter responseWriter = response.getWriter();
		String msg = msgOut.toString();
		System.out.println(msg);
		responseWriter.println(msg);
        
        Optional<UserProfile> opt = manager.getProfile();
        if ( opt.isPresent()) {
            UserProfile profile = opt.get();
            String uuid = profile.getId(); 
                
            // Extract attributes (Keycloak standardizes these as strings)
            String email = (String) profile.getAttribute("email");
            String firstName = (String) profile.getAttribute("given_name");
            String lastName = (String) profile.getAttribute("family_name");

            System.out.println("User UUID: " + uuid);
            responseWriter.println("User UUID: " + uuid);
            System.out.println("User Email: " + email);
            responseWriter.println("User Email: " + email);
            System.out.println("User Name: " + lastName + ", " + firstName);
            responseWriter.println("User Name: " + lastName + ", " + firstName);
            System.out.println("Full Profile Data: " + profile.getAttributes());
            responseWriter.println("Full Profile Data: " + profile.getAttributes());
        } else {
        	System.out.println("No User Profile information.");
            responseWriter.println("No User Profile information");
        }
        dumpRequestHeaders(request, responseWriter);
        dumpResponseHeaders(response, responseWriter);
        responseWriter.flush();
        response.flushBuffer();
	}
    
	public static void dumpRequestHeaders(HttpServletRequest req, PrintWriter writer) {
    	Enumeration<String> headerNames = req.getHeaderNames();
        System.out.println(">>> Request Headers:");
        if ( writer != null ) writer.println(">>> Request Headers:");
        while (headerNames.hasMoreElements()) {
        	String name = headerNames.nextElement();
        	String header = req.getHeader(name);
            System.out.println("  " + name + " :\t" + header);
            if ( writer != null ) writer.println("  " + name + " :\t" + header);
        }
	}
	protected void dumpResponseHeaders(HttpServletResponse resp, PrintWriter writer) {
        System.out.println(">>> Response Headers:");
        writer.println(">>> Response Headers:");
        resp.getHeaderNames().forEach(headerName -> {
            String header = resp.getHeader(headerName);
            System.out.println("  " + headerName + " :\t" + header);
            writer.println("  " + headerName + " :\t" + header);
        });
	}

    /**
     * Response wrapper to buffer response output in memory for logging.
     */
    private static class LoggingResponseWrapper extends HttpServletResponseWrapper {

        private final ByteArrayOutputStream captureStream = new ByteArrayOutputStream();
        private ServletOutputStream servletOutputStream;
        private PrintWriter printWriter;

        public LoggingResponseWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public ServletOutputStream getOutputStream() {
            if (printWriter != null) {
                throw new IllegalStateException("getWriter() has already been called.");
            }
            if (servletOutputStream == null) {
                servletOutputStream = new ServletOutputStream() {
                    @Override
                    public boolean isReady() { return true; }
                    @Override
                    public void setWriteListener(WriteListener writeListener) {}
                    @Override
                    public void write(int b) { captureStream.write(b); }
                    @Override
                    public void write(byte[] b, int off, int len) { captureStream.write(b, off, len); }
                };
            }
            return servletOutputStream;
        }

        @Override
        public PrintWriter getWriter() throws IOException {
            if (servletOutputStream != null) {
                throw new IllegalStateException("getOutputStream() has already been called.");
            }
            if (printWriter == null) {
                printWriter = new PrintWriter(new OutputStreamWriter(captureStream, getCharacterEncoding()));
            }
            return printWriter;
        }

        public byte[] getCapturedBytes() {
            if (printWriter != null) {
                printWriter.flush();
            }
            return captureStream.toByteArray();
        }

        public String getCapturedAsString() throws IOException {
            if (printWriter != null) {
                printWriter.flush();
            }
            return captureStream.toString(getCharacterEncoding());
        }
    }
}
