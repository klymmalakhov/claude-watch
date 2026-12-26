package dev.klym.watchprobe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.net.Uri;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

import sim.Room;
import sim.Sim;

/** Whole calls, from the tap on the watch to the hang-up. */
public class CallTest {
    private static final String TALK = WatchContacts.TALK_NUMBER;
    private static final String NOTE = WatchContacts.NOTE_NUMBER;

    @Rule
    public final TemporaryFolder files = new TemporaryFolder();

    @Before
    public void startClean() throws Exception {
        waitFor(3000, () -> WatchCall.current == null && Sim.service == null);
        Sim.reset(files.getRoot());
    }

    @After
    public void nothingCrashed() {
        assertNull("crash on the main thread", Sim.crash);
    }

    // --- The call from the watch is redirected to the app ---

    @Test
    public void appAnswersTheCallFromTheWatch() throws Exception {
        dial(TALK);
        waitForEnd(30_000);

        assertEchoTestPassed();
        assertEquals(1, count("redirected"));
        assertFalse("cancelled", has("cancelled"));
        assertFalse("second call", has("incoming"));
        assertFalse("must stay a normal phone call", has("self-managed"));
        assertTrue("otherwise Android mutes the microphone", has("voip audio"));
        assertTrue(has("address tel:" + TALK));
        assertTrue("the watch shows the call before the answer", Sim.first.get("active") - Sim.first.get("dialing") >= 900);
        assertResult(Report.ANSWER, "1через 1.");
        assertResult(Report.START_TALK, "1через");
    }

    @Test
    public void threeCallsInARow() throws Exception {
        for (int i = 1; i <= 3; i++) {
            dial(TALK);
            waitForEnd(30_000, i);
        }

        assertFalse(Sim.events.toString(), has("the watch refuses"));
        assertEquals(3, count("active"));
        assertResult(Report.AGAIN, "1поймано звонков: 3");
        assertFalse(Sim.watchBusy);
    }

    @Test
    public void noteRightAfterTheEchoTest() throws Exception {
        dial(TALK);
        waitForEnd(30_000);
        Room.talker = Room.Talker.NON_STOP;
        dial(NOTE);
        waitFor(8000, () -> count("record") == 2);
        Thread.sleep(300);
        hangUp();
        waitForEnd(5000, 2);

        assertResult(Report.NOTE, "1");
        assertResult(Report.HANG_UP, "1");
    }

    @Test
    public void secondCallDuringACallIsRefused() throws Exception {
        dial(TALK);
        waitFor(8000, () -> has("say Скажи фразу"));
        phoneReceives(TALK);
        waitForEnd(30_000);

        assertEquals(1, count("second call refused"));
        assertEquals(1, count("active"));
        assertEchoTestPassed();
    }

    @Test
    public void hangUpBeforeTheAnswer() throws Exception {
        dial(TALK);
        waitFor(3000, () -> has("dialing"));
        Thread.sleep(100);
        hangUp();
        waitFor(3000, () -> has("destroyed") && Sim.service == null);
        Thread.sleep(4500);

        assertFalse("answered", has("active"));
        assertFalse("rang back after the hang-up", has("incoming"));
        assertNull(Sim.service);
    }

    @Test
    public void hangUpDuringTheGreeting() throws Exception {
        dial(TALK);
        waitFor(8000, () -> has("say Скажи фразу"));
        hangUp();
        waitForEnd(4000);

        assertFalse(has("beep"));
        assertFalse(has("file "));
        assertResult(Report.HANG_UP, "1");
    }

    @Test
    public void hangUpInTheMiddleOfAPhrase() throws Exception {
        Room.phraseMs = 20_000;
        dial(TALK);
        waitFor(8000, () -> has("beep"));
        Thread.sleep(200);
        hangUp();
        waitForEnd(4000);

        assertFalse(has("played"));
        assertResult(Report.HANG_UP, "1");
    }

    @Test
    public void otherNumbersAreLeftAlone() throws Exception {
        for (String number : new String[] {"000", "112", "+61412345678", "131450"}) dial(number);
        Thread.sleep(300);

        assertEquals(4, count("placed unmodified"));
        assertFalse(has("cancelled"));
        assertFalse(has("redirected"));
        assertFalse(has("startForegroundService"));
        String log = Report.read(Sim.app);
        assertFalse(log, log.contains("звонок на") || log.contains("61412345678") || log.contains("131450"));
    }

    // --- Taking turns ---

    /** 0.1.1 failed this one on a real watch: I counted from one and it heard me from eight. */
    @Test
    public void wordsBeforeTheBeepAreKept() throws Exception {
        Room.speed = 4;
        Room.talker = Room.Talker.AFTER_VOICE;
        dial(TALK);
        waitForEnd(60_000);

        assertEchoTestPassed();
        for (double s : loudSeconds("fraza-")) assertTrue("kept " + s + " of 2.0 s", s >= 1.95);
    }

    @Test
    public void beepIsHeard() throws Exception {
        dial(TALK);
        waitForEnd(30_000);

        assertFalse(has("silent beep"));
        for (double s : loudSeconds("fraza-")) assertTrue("kept " + s + " of 2.0 s", s >= 1.9);
    }

    @Test
    public void echoOfTheAppIsNotSpeech() throws Exception {
        Room.speed = 4;
        Room.echo = 3000;
        Room.phrases = 0;
        dial(TALK);
        waitForEnd(60_000);

        assertFalse("nobody spoke", has("played"));
        assertEquals(2, count("beep"));
        String log = Report.read(Sim.app);
        assertTrue(log, log.matches("(?s).*голос приложения в микрофоне часов: громкость до [23]\\d{3} .*"));
    }

    @Test
    public void silenceAfterTwoPhrases() throws Exception {
        Room.phrases = 2;
        dial(TALK);
        waitForEnd(40_000);

        assertResult(Report.MIC, "1речь слышна 2 из 4");
    }

    // --- Notes ---

    @Test
    public void longNoteIsSavedOnHangUp() throws Exception {
        Room.talker = Room.Talker.NON_STOP;
        dial(NOTE);
        waitFor(8000, () -> has("record"));
        Thread.sleep(2600); // about 50 s on the fast clock
        hangUp();
        waitForEnd(5000);

        assertResult(Report.HANG_UP, "1");
        assertResult(Report.NOTE, "1");
        assertResult(Report.MIC, "1речь слышна 1 из 1");
        assertResult(Report.START_NOTE, "1через");
        assertFalse("only a beep, no voice prompt", has("say "));
        assertEquals(1, count("beep"));
        assertTrue(has("address tel:" + NOTE));
        assertTrue(has("notify Заметка записана"));
        assertTrue("saved before the service stops", indexOf("service destroyed") > indexOf("file zametka-"));

        File wav = saved("zametka-").get(0);
        int bytes = ByteBuffer.wrap(Files.readAllBytes(wav.toPath())).order(ByteOrder.LITTLE_ENDIAN).getInt(40);
        double seconds = bytes / 32_000.0;
        assertEquals("size in the header", wav.length() - Wav.HEADER, bytes);
        assertTrue(seconds + " s", seconds > 20);
        assertEquals("half of the time is speech", seconds / 2, loudSeconds("zametka-").get(0), 2.2);
    }

    @Test
    public void shortNoteKnowsItsMicrophone() throws Exception {
        Room.talker = Room.Talker.NON_STOP;
        dial(NOTE);
        waitFor(8000, () -> has("record"));
        Thread.sleep(250); // about 5 s, before the first log line at 10 s
        hangUp();
        waitForEnd(5000);

        assertTrue(result(Report.MIC), result(Report.MIC).contains("микрофон часов"));
    }

    // --- Fallback: cancel and ring the watch back ---

    @Test
    public void undeliveredCallIsRungBack() throws Exception {
        Sim.redirectDelivered = false;
        dial(TALK);
        waitForEnd(40_000);

        assertEchoTestPassed();
        assertEquals(1, count("incoming"));
        assertTrue(Report.read(Sim.app).contains("не отдал звонок приложению"));
        assertFalse("the watch can dial again", Sim.watchBusy);
    }

    @Test
    public void refusedRedirectIsCancelledAndRungBack() throws Exception {
        Sim.redirectRefused = true;
        dial(TALK);
        waitForEnd(40_000);

        assertEchoTestPassed();
        assertEquals(1, count("cancelled"));
        assertEquals(1, count("incoming"));
    }

    @Test
    public void fallbackChosenByTheUser() throws Exception {
        RingService.setRingsBack(Sim.app, true);
        dial(TALK);
        long dialled = Sim.now();
        waitForEnd(40_000);

        assertEchoTestPassed();
        assertFalse(has("redirected"));
        assertEquals(1, count("cancelled"));
        assertTrue(has("self-managed"));
        long shown = Sim.first.get("cancelled") - dialled;
        assertTrue("the watch shows its call first: " + shown, shown >= 1000);
        assertTrue("Telecom gives up after 5 s: " + shown, shown < 4000);
        long pause = Sim.first.get("incoming") - Sim.first.get("cancelled");
        assertTrue("not within 2 s after a call: " + pause, pause >= 2500);
    }

    @Test
    public void fallbackTwiceInARow() throws Exception {
        RingService.setRingsBack(Sim.app, true);
        for (int i = 1; i <= 2; i++) {
            dial(TALK);
            waitForEnd(40_000, i);
        }

        assertFalse(Sim.events.toString(), has("the watch refuses"));
        assertEquals(2, count("active"));
    }

    @Test
    public void fallbackRingsOnceForTwoDials() throws Exception {
        RingService.setRingsBack(Sim.app, true);
        phoneReceives(TALK);
        phoneReceives(TALK);
        waitForEnd(40_000);

        assertEquals(2, count("cancelled"));
        assertEquals(1, count("incoming"));
    }

    @Test
    public void busyTelecomIsRetried() throws Exception {
        RingService.setRingsBack(Sim.app, true);
        Sim.busyTries = 3;
        dial(TALK);
        waitForEnd(40_000);

        assertEquals(1, count("incoming"));
        assertResult(Report.ANSWER, "1");
    }

    @Test
    public void busyTelecomIsNotRetriedForever() throws Exception {
        RingService.setRingsBack(Sim.app, true);
        Sim.busyTries = 1000;
        dial(TALK);
        waitFor(15_000, () -> result(Report.ANSWER).startsWith("0"));

        assertResult(Report.ANSWER, "0");
        waitFor(1000, () -> Sim.service == null);
        assertNull(Sim.service);
    }

    @Test
    public void callStartedFromThePhone() throws Exception {
        RingService.ringNow(Sim.app, WatchContacts.TALK);
        long tapped = Sim.now();
        waitForEnd(30_000);

        assertTrue(Sim.first.get("incoming") - tapped < 500);
        assertEquals(3, count("played"));
    }

    // --- When something on the phone does not work ---

    @Test
    public void foregroundServiceRefused() throws Exception {
        Sim.serviceAllowed = false;
        dial(TALK);
        waitFor(30_000, () -> has("destroyed") && has("tts shutdown"));

        assertTrue(has("active"));
        assertTrue(Report.read(Sim.app).contains("не дала запустить службу"));
        Thread.sleep(4500);
        assertFalse("rang back after a call that took place", has("incoming"));
    }

    @Test
    public void microphoneServiceTypeRefused() throws Exception {
        Sim.microphoneTypeAllowed = false;
        dial(TALK);
        waitForEnd(30_000);

        assertTrue("phone call type only", has("foreground 4"));
        assertTrue(Report.read(Sim.app).contains("только звонок"));
    }

    @Test
    public void lostAudioReturnsToTheWatch() throws Exception {
        Sim.dropAudioOnce = true;
        dial(TALK);
        waitForEnd(30_000);

        assertTrue(has("ask route 2"));
        assertTrue(result(Report.ROUTE), result(Report.ROUTE).contains("обрывов 1"));
        assertResult(Report.MIC, "1");
    }

    @Test
    public void deadMicrophoneIsReported() throws Exception {
        Sim.microphoneDead = true;
        dial(TALK);
        waitForEnd(40_000);

        assertResult(Report.MIC, "0");
        assertTrue(result(Report.MIC), result(Report.MIC).contains("Полная тишина"));
        assertFalse(has("played"));
        assertEquals("asks once more, then ends", 1, count("say Ничего не слышу"));
    }

    @Test
    public void callWithoutTheWatchIsReported() throws Exception {
        Sim.bluetooth = false;
        dial(TALK);
        waitForEnd(40_000);

        assertResult(Report.ROUTE, "0");
        assertResult(Report.MIC, "0");
        assertTrue(result(Report.MIC), result(Report.MIC).contains("микрофон телефона"));
    }

    @Test
    public void echoTestWithoutTts() throws Exception {
        Sim.ttsWorks = false;
        dial(TALK);
        waitFor(30_000, () -> has("destroyed") && Sim.service == null);

        assertEquals(3, count("played"));
    }

    @Test
    public void phoneStateIsLoggedAfterTheCall() throws Exception {
        PhoneState.watch(Sim.app);
        dial(TALK);
        waitFor(8000, () -> has("say Скажи фразу"));
        hangUp();
        waitForEnd(4000);
        waitFor(6000, () -> Report.read(Sim.app).contains("через 4 с после звонка"));

        String log = Report.read(Sim.app);
        assertTrue(log, log.contains("через 1 с после звонка: звук обычный (звонка нет)"));
        assertTrue(log, log.contains("голосовой канал закрыт"));
    }

    @Test
    public void reportWithoutBluetoothPermission() {
        Sim.bluetoothPermission = false;

        assertTrue(PhoneState.now(Sim.app).contains("Bluetooth не проверен"));
    }

    // --- Actions ---

    /** A tap on a contact. The watch refuses while it thinks that a call is in progress. */
    private static void dial(String number) throws Exception {
        if (Sim.watchBusy) {
            Sim.log("the watch refuses");
            return;
        }
        if (WatchContacts.modeFor(number) != WatchContacts.NONE) Sim.watchBusy = true;
        phoneReceives(number);
    }

    private static void phoneReceives(String number) throws Exception {
        Sim.post(0, () -> new RedirectService().onPlaceCall(Uri.fromParts("tel", number, null), null, false));
        Thread.sleep(50);
    }

    private static void hangUp() {
        Sim.post(0, () -> Sim.connection.onDisconnect());
    }

    private static void waitFor(long ms, BooleanSupplier condition) throws InterruptedException {
        long until = Sim.now() + ms;
        while (!condition.getAsBoolean() && Sim.now() < until) Thread.sleep(10);
    }

    private static void waitForEnd(long ms) throws Exception {
        waitForEnd(ms, 1);
    }

    /** Waits until this many calls are over and nothing is left running. */
    private static void waitForEnd(long ms, int calls) throws Exception {
        waitFor(ms, () -> count("destroyed") == calls && count("tts shutdown") == calls && Sim.service == null);
        assertEquals(Sim.events.toString(), calls, count("destroyed"));
        assertNull("the service is still running", Sim.service);
    }

    // --- Checks ---

    private static void assertEchoTestPassed() {
        assertFalse("went to the network", has("placed"));
        assertEquals("phrases played back", 3, count("played"));
        assertEquals("phrases saved", 3, count("file fraza-"));
        assertEquals("a beep before each phrase", 3, count("beep"));
        assertEquals("one microphone for the whole call", 1, count("record"));
        assertTrue(has("notify проверка текста"));
        assertResult(Report.MIC, "1речь слышна 3 из 3");
        assertResult(Report.ROUTE, "1");
        assertResult(Report.LOCKED, "1");
        assertTrue(result(Report.ANSWER), result(Report.ANSWER).contains("после набора"));
    }

    /** A stored result starts with 1 (passed) or 0 (failed). */
    private static void assertResult(String key, String prefix) {
        assertTrue(key + ": " + result(key), result(key).startsWith(prefix));
    }

    private static String result(String key) {
        return String.valueOf(Sim.prefs.get(key));
    }

    private static boolean has(String event) {
        return count(event) > 0;
    }

    private static int count(String event) {
        synchronized (Sim.events) {
            return (int) Sim.events.stream().filter(e -> e.startsWith(event)).count();
        }
    }

    private static int indexOf(String event) {
        for (int i = 0; i < Sim.events.size(); i++) {
            if (Sim.events.get(i).startsWith(event)) return i;
        }
        return -1;
    }

    private static List<File> saved(String prefix) {
        File[] found = Sim.dir.listFiles((dir, name) -> name.startsWith(prefix));
        Arrays.sort(found);
        return Arrays.asList(found);
    }

    /** How much loud sound each saved recording has. */
    private static List<Double> loudSeconds(String prefix) throws IOException {
        int frame = 640; // 20 ms
        List<Double> result = new ArrayList<>();
        for (File f : saved(prefix)) {
            byte[] wav = Files.readAllBytes(f.toPath());
            int loud = 0;
            for (int at = Wav.HEADER; at + frame <= wav.length; at += frame) {
                if (Wav.peak(Arrays.copyOfRange(wav, at, at + frame), frame) > 2000) loud++;
            }
            result.add(loud * 0.02);
        }
        return result;
    }
}
