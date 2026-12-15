package cl.ucn.disc.arqsist.library;
import cl.ucn.disc.arqsist.library.grpc.MemberClient;
import cl.ucn.disc.arqsist.library.model.Member;
import cl.ucn.disc.arqsist.library.service.NotFoundException;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MemberClientApp {
    private static final Logger log = LoggerFactory.getLogger(MemberClientApp.class);
    private static final String GRPC_HOST = "127.0.0.1";
    private static final int GRPC_PORT = 50051;

    public static void main(String[] args) {
        String grpcTargetHost = System.getenv().getOrDefault("GRPC_TARGET_HOST", GRPC_HOST);
        log.info("config GRPC_TARGET_HOST={}", grpcTargetHost);

        try (MemberClient client = new MemberClient(grpcTargetHost, GRPC_PORT)) {
            for (Member member : client.findAll()) {
                log.info("member {}: {} <{}>", member.getId(), member.getName(), member.getEmail());
            }
            for (String arg : args) {
                Member member = client.findById(Integer.parseInt(arg));
                log.info("member {}: {} <{}>", member.getId(), member.getName(), member.getEmail());
            }
        } catch (NotFoundException e) {
            log.error("member not found: {}", e.getMessage());
            System.exit(1);
        } catch (IllegalArgumentException e) {
            log.error("invalid argument: {}", e.getMessage());
            System.exit(1);
        } catch (StatusRuntimeException e) {
            log.error("the gRPC call failed: {}", e.getStatus());
            System.exit(1);
        }
    }
}
