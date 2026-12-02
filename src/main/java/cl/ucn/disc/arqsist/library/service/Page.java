package cl.ucn.disc.arqsist.library.service;
import java.util.List;

public record Page<T>(List<T> items, int page, int size, long total) {
}
