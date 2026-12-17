# Re-import

The texture re-import path: a directory watch, a deferred load queue, and a refresh that leaves the model alone.

## The workflow

Change the texture file on disk, and the model picks up the new art. The element tree, the UVs, the animations and the undo stack are all left as they were.

That is the whole point of the path. The artwork and the model are edited in different places, by different people, and the model is the expensive one to redo. A reload that reset the model would make the workflow pointless.

The Java implementation shipped this. The port keeps it, because it is the feature the editor is actually for.

## The watch service

The watch lives in `util/watchservice/`, three small classes.

`Service` is the base: a thing that starts and stops.

`DirectoryWatchService` adds registration and the listener interface. A caller registers a listener for a directory, optionally narrowed by glob patterns, and the listener is told when a file is created, modified or deleted. All three callbacks have empty defaults, so a listener implements only the one it cares about.

`SimpleDirectoryWatchService` is the implementation, over the JDK's own watch service. It keeps three concurrent maps: watch key to directory, directory to listeners, and listener to glob patterns.

Registering a directory that is not a directory is an error rather than a silent no-op. Registering with no patterns matches everything. The service runs on its own thread, takes events from the watch service, and notifies the listeners whose patterns match the file that changed.

Two behaviours are deliberate. An overflow of the event queue ends the batch without notifying anyone, because the events that were lost cannot be attributed to a file. A watch key that can no longer be reset is dropped, and the thread exits once no keys remain.

## Who watches what

Each loaded texture watches its own file. When a texture entry is created, it registers a listener for the file's parent directory with the file's name as the pattern, and starts a watch service.

The listener asks one question first: is the autoreload preference on? If it is not, the change is ignored and nothing happens.

If it is, the listener queues a pending texture for that entry and the reload happens on the application's own schedule rather than on the watch thread.

The Java implementation gave every texture entry its own watch service, and therefore its own thread. A project with a dozen textures had a dozen threads watching a dozen directories.

## The pending texture

`model/PendingTexture.java` is the unit of deferred work.

It holds the file to load, an optional callback to report the outcome, the project type it belongs to, and the texture entry when the pending work is an external reload of something already loaded.

It also carries the three flags that say what the load should do beyond loading: replace every texture in the project, replace the textures of the selected element only, and record the texture's size in the size table.

The load delay is the important part. The field's default is three frames, and the comment says why: a paint program writing the file in an unusual way made the editor crash when the file was read the instant it changed. Waiting a few frames costs nothing and removes the race. The watch path asks for three frames; the document importer asks for none, because a texture being loaded for the first time has no half-written file to race with.

The queue itself is drained in the render loop. Each frame every pending texture with a delay still counting down is put back and skipped; the rest are loaded. A reload therefore never lands in the middle of a frame.

## The reload does not touch the model

Reloading an already-loaded texture reads the file again, checks that both dimensions are still a multiple of eight, and replaces the entry's texture and its thumbnail.

It stops there. The entry keeps its code, so every face pointing at that code gets the new art, and nothing else in the model is read or written. No element is touched, no UV is recomputed, no undo entry is created.

A file that stops being a multiple of eight is refused. The new texture is released and the entry keeps the art it already had, so a bad save cannot blank a face.

## The manual path

The same reload is available on demand. The reload command queues a pending texture for every entry in the project's texture table, with no delay, and the Project menu offers it as "Reload textures now".

The autoreload preference governs the automatic path only. Turning it off means a changed file is ignored until the reload is asked for, which is what a user working on a large texture sheet wants while a file is still being written.

## Where the path sits in the module map

The watcher is storage: it touches the filesystem and nothing else, so it belongs in the module that owns files. The reconcile that turns a changed file into refreshed texture data belongs in the layer that converts between a format and the model.

See [[modules]] and [[architecture]] for where those two sit.

## Where to go next

The document the texture belongs to, and the session that holds the model the reload leaves alone.

- [[formats]] — the document and the texture format
- [[file-formats]] — how a texture code becomes a path, and back
- [[session]] — the model the reload does not touch
- [[editor]] — the editing session in the module map
