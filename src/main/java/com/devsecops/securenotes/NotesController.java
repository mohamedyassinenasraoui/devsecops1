package com.devsecops.securenotes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notes")
class NotesController {
    record Draft(@NotBlank @Size(max = 120) String title,
                 @NotBlank @Size(max = 4096) String content) {}
    record Note(UUID id, String title, String content, Instant createdAt) {}

    private final ConcurrentHashMap<UUID, Note> notes = new ConcurrentHashMap<>();

    @GetMapping
    List<Note> list() {
        return notes.values().stream().sorted(Comparator.comparing(Note::createdAt)).toList();
    }

    @GetMapping("/{id}")
    Note get(@PathVariable UUID id) {
        return requireNote(notes.get(id));
    }

    @PostMapping
    ResponseEntity<Note> create(@Valid @RequestBody Draft draft) {
        Note note = new Note(UUID.randomUUID(), draft.title(), draft.content(), Instant.now());
        notes.put(note.id(), note);
        return ResponseEntity.created(URI.create("/api/notes/" + note.id())).body(note);
    }

    @PutMapping("/{id}")
    Note update(@PathVariable UUID id, @Valid @RequestBody Draft draft) {
        return requireNote(notes.computeIfPresent(id, (key, old) ->
                new Note(key, draft.title(), draft.content(), old.createdAt())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        requireNote(notes.remove(id));
    }

    private Note requireNote(Note note) {
        if (note == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return note;
    }
}
