package gnp.ws;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.Date;
import java.util.Enumeration;

import jakarta.servlet.*;
import jakarta.servlet.http.*;


/**
 * Servlet implementation class SimpleServer
 */
public class SimpleServer extends HttpServlet {
	private static final long serialVersionUID = 1L;

    /**
     * Default constructor. 
     */
    public SimpleServer() {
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
        
        LoggingResponseWrapper wrappedResponse = new LoggingResponseWrapper(response);
        PrintWriter responseWriter = wrappedResponse.getWriter();
		String msg = msgOut.toString();
		System.out.println(msg);
		responseWriter.println(msg);
        dumpRequestHeaders(request, responseWriter);
        dumpResponseHeaders(wrappedResponse, responseWriter);
		response.getWriter().append(msg);
        response.getWriter().flush();
        response.flushBuffer();
	}
    
	protected void dumpRequestHeaders(HttpServletRequest req, PrintWriter writer) {
    	Enumeration<String> headerNames = req.getHeaderNames();
        System.out.println(">>> Request Headers:");
        writer.println(">>> Request Headers:");
        while (headerNames.hasMoreElements()) {
        	String name = headerNames.nextElement();
        	String header = req.getHeader(name);
            System.out.println("  " + name + " :\t" + header);
            writer.println("  " + name + " :\t" + header);
        }
	}
	protected void dumpResponseHeaders(HttpServletResponseWrapper resp, PrintWriter writer) {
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
