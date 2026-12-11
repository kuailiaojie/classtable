import assert from 'node:assert/strict';
import test from 'node:test';
import { analyzeSources, dependencyCycles, kotlinTokens } from './check-architecture.mjs';

const fixture = (file, body) => ({
  file,
  source: `package com.kxin.classtable.${file.slice(0, file.lastIndexOf('/')).replaceAll('/', '.')}\n${body}`,
});
const errors = (sources, exceptions = []) => analyzeSources(sources, exceptions).errors.join('\n');

test('domain accepts models but rejects aliased storage and fully qualified platform I/O', () => {
  assert.equal(errors([fixture('domain/Rule.kt', 'import java.time.LocalDate')]), '');
  assert.match(errors([fixture('domain/Rule.kt', 'import com.kxin.classtable.data.CourseRepository as Store')]), /forbidden dependency/);
  assert.match(errors([fixture('domain/Rule.kt', 'val url = java.net.URL("https://example.com")')]), /domain cannot depend/);
  assert.match(errors([fixture('domain/Rule.kt', 'import kotlinx.coroutines.Dispatchers')]), /domain cannot depend/);
});

test('repository cannot bypass boundary with a fully qualified name', () => {
  assert.match(errors([fixture('data/Repository.kt', 'val planner: com.kxin.classtable.notify.ReminderPlanner? = null')]), /forbidden dependency/);
});

test('storage and UI boundaries apply inside the data module too', () => {
  assert.match(errors([fixture('data/local/Entity.kt', 'import com.kxin.classtable.data.AuthRepository')]), /forbidden dependency/);
  assert.match(errors([fixture('ui/Screen.kt', 'import com.kxin.classtable.data.local.CourseEntity')]), /forbidden dependency/);
  assert.equal(errors([fixture('data/local/Entity.kt', 'import com.kxin.classtable.domain.model.Course')]), '');
});

test('nested comments, strings, raw strings and character literals do not create dependencies', () => {
  const body = `
    /* outer /* import android.os.Build */ still commented */
    // import com.kxin.classtable.data.CourseRepository
    val example = "com.kxin.classtable.data.CourseRepository"
    val json = """{"name":"com.kxin.classtable.data.CourseRepository"}"""
    val quote = '\\''
  `;
  assert.equal(errors([fixture('domain/Rule.kt', body)]), '');
  assert.ok(kotlinTokens(body).filter((token) => token.kind === 'string').length >= 3);
});

test('one preference key has one owner, including aliased and named factory calls', () => {
  const first = fixture('data/Settings.kt', 'val accent = stringPreferencesKey("accent_hex")');
  const second = fixture('widget/Prefs.kt', 'import androidx.datastore.preferences.core.stringPreferencesKey as key\nval accent = key(name = "accent_hex")');
  assert.match(errors([first, second]), /duplicate preference key accent_hex/);
  assert.match(errors([fixture('data/Settings.kt', 'val key = stringPreferencesKey(dynamicName)')]), /literal names/);
});

test('exceptions are exact, justified and removed when no longer needed', () => {
  const dependency = 'com.kxin.classtable.notify.ReminderPlanner';
  const exception = { file: 'data/Worker.kt', target: dependency, reason: 'Existing Android entry point' };
  assert.equal(errors([fixture('data/Worker.kt', `import ${dependency}`)], [exception]), '');
  assert.match(errors([fixture('data/Other.kt', `import ${dependency}`)], [exception]), /forbidden dependency/);
  assert.match(errors([fixture('data/Worker.kt', '')], [exception]), /Stale exception/);
  assert.match(errors([fixture('data/Worker.kt', `import ${dependency}`)], [{ ...exception, file: 'data/*' }]), /Invalid or duplicate/);
});

test('wildcard imports and incorrect package placement fail', () => {
  assert.match(errors([fixture('ui/Screen.kt', 'import com.kxin.classtable.data.*')]), /wildcard import/);
  assert.match(errors([{ file: 'domain/Rule.kt', source: 'package com.kxin.classtable.data' }]), /package must be/);
});

test('settings DataStore cannot gain a second owner or a second instance in the owner file', () => {
  const owner = fixture('data/SettingsDataStore.kt', 'val store by preferencesDataStore(name = "settings")');
  assert.equal(errors([owner]), '');
  assert.match(errors([owner, fixture('widget/Prefs.kt', 'val other by preferencesDataStore(name = "settings")')]), /DataStore creation belongs/);
  assert.match(errors([{ ...owner, source: owner.source + '\nval other by preferencesDataStore(name = "settings")' }]), /Only one Preferences DataStore/);
});

test('canonical course time precedence cannot be copied back into a consumer', () => {
  assert.match(errors([fixture('widget/Data.kt', 'val start = c.customStartMinute ?: settings.periods.getOrNull(c.startPeriod - 1)?.start')]), /use Schedule/);
  assert.equal(errors([fixture('widget/Data.kt', 'val start = Schedule.courseStartMinute(c, periods)')]), '');
});

test('cycle detection finds whole strongly connected components', () => {
  const graph = new Map([['data', new Set(['notify'])], ['notify', new Set(['ui'])], ['ui', new Set(['data'])]]);
  assert.deepEqual(dependencyCycles(graph), [['data', 'notify', 'ui']]);
  assert.deepEqual(dependencyCycles(new Map([['data', new Set(['domain'])]])), []);
});

test('preference keys decode escaped literals and reject computed or interpolated names', () => {
  const owner = fixture('data/Settings.kt', 'val accent = stringPreferencesKey("accent_hex")');
  const escaped = fixture('widget/Prefs.kt', 'val accent = stringPreferencesKey("accent' + '\\u005f' + 'hex")');
  assert.match(errors([owner, escaped]), /duplicate preference key accent_hex/);
  for (const argument of ['"accent_" + "hex"', '"$prefix"', '"${prefix}"', "'x'"]) {
    assert.match(errors([fixture('data/Settings.kt', `val key = stringPreferencesKey(${argument})`)]), /literal names/);
  }
  assert.equal(errors([fixture('data/Settings.kt', 'val key = stringPreferencesKey(name = "accent_hex",)')]), '');
});

test('domain rejects filesystem I/O and a qualified root activity remains a valid exact exception', () => {
  for (const imported of ['java.nio.file.Files', 'java.util.Scanner', 'kotlin.io.path.Path']) {
    assert.match(errors([fixture('domain/Rule.kt', `import ${imported}`)]), /domain cannot depend/);
  }
  const target = 'com.kxin.classtable.MainActivity';
  const exception = { file: 'notify/Notifier.kt', target, reason: 'Existing PendingIntent target' };
  assert.equal(errors([fixture('notify/Notifier.kt', `import ${target}`)], [exception]), '');
  assert.match(errors([fixture('notify/Notifier.kt', `import ${target}`)], [{ ...exception, target: 'com.kxin.classtable' }]), /Invalid or duplicate/);
  assert.match(errors([fixture('notify/Notifier.kt', `import ${target}`)], [{ ...exception, file: '../Notifier.kt' }]), /Invalid or duplicate/);
});

test('an empty checkout cannot silently pass architecture validation', () => {
  assert.match(errors([]), /No Kotlin production sources/);
});
