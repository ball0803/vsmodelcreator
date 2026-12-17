// Convention plugin: forward the golden corpus and its `-D` overrides to a module's test JVMs.
//
// The corpus is a gitignored set of real model JSON documents and their textures under test/corpus, and
// a build script that grows its own copy of the sample-resolution pair drifts: one module forwards an
// explicit `-D` verbatim while another resolves and existence-checks it, and the default table disagrees
// about which properties even have one.  Since the failure mode of getting it wrong is a gated test that
// skips while its sample sits on disk, one implementation is worth more here than in most places.
//
// A module declares what it wants and nothing else:
//
//     vsmcTestCorpus {
//         maxHeap("4g")
//         sample("model.sample", "model.probe")
//         sampleWithCorpusDefault("texture.sample", "textures/reference.png")
//         flag("vsmc.requireGl")
//     }
//
// Resolution rules (explicit `-D` wins, corpus default second, else the test self-skips) are in
// at.vintagestory.modelcreator.buildlogic.resolveCorpusSample, and the shared default table in
// at.vintagestory.modelcreator.buildlogic.sharedCorpusDefault.  Read those before adding a property.

import at.vintagestory.modelcreator.buildlogic.TestCorpusExtension
import at.vintagestory.modelcreator.buildlogic.resolveCorpusSample

val vsmcTestCorpus = extensions.create<TestCorpusExtension>("vsmcTestCorpus")

// Captured as plain Files so the configuration cache stores values, not a project reference.
val repositoryRoot = rootDir

/** The local golden corpus root.  Gitignored, so absent on CI and on a fresh clone. */
val corpusDirectory = rootDir.resolve("test/corpus")

tasks.withType<Test>().configureEach {
	// Read at task-realization time, which is after the module's `vsmcTestCorpus { }` block has run.
	vsmcTestCorpus.testMaxHeap?.let { heapSize ->
		maxHeapSize = heapSize
	}

	for (sampleProperty in vsmcTestCorpus.sampleProperties) {
		resolveCorpusSample(repositoryRoot, corpusDirectory, sampleProperty)?.let { resolvedValue ->
			systemProperty(sampleProperty.name, resolvedValue)
		}
	}

	for (flagName in vsmcTestCorpus.flagProperties) {
		System.getProperty(flagName)?.let { flagValue ->
			systemProperty(flagName, flagValue)
		}
	}
}