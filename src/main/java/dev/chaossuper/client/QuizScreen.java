package dev.chaossuper.client;

import dev.chaossuper.net.Net;
import dev.chaossuper.personality.Personality;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The Personality Quiz: eight questions, each answer nudging you toward one or two personalities; the top score wins
 * (ties broken at random). Ops (or everyone, if the server allows it) can also pick straight from the list.
 */
public class QuizScreen extends Screen {
    private record Answer(String key, Personality a, int ap, Personality b, int bp) {}

    private static Answer ans(String key, Personality a, int ap) { return new Answer(key, a, ap, null, 0); }
    private static Answer ans(String key, Personality a, int ap, Personality b, int bp) { return new Answer(key, a, ap, b, bp); }

    private static final Personality SP = Personality.SPEEDY, CL = Personality.CLEVER, TO = Personality.TOUGH, ED = Personality.EDGY,
        KI = Personality.KIND, FI = Personality.FIERY, PS = Personality.PSYCHIC, SL = Personality.SLY, EA = Personality.EASYGOING,
        ME = Personality.MECHANICAL, CO = Personality.COPYCAT, AC = Personality.ACROBATIC, NO = Personality.NOBLE, RE = Personality.RECKLESS,
        CH = Personality.CHEERFUL, MI = Personality.MIMIC, TR = Personality.TREASURE, WI = Personality.WINDY, GU = Personality.GUARDIAN;

    private static final List<List<Answer>> QUESTIONS = List.of(
        List.of(ans("1a", SP, 2), ans("1b", CL, 2), ans("1c", TO, 2), ans("1d", CO, 2)),
        List.of(ans("2a", SP, 1, KI, 1), ans("2b", KI, 2), ans("2c", ED, 2), ans("2d", CL, 1, PS, 1)),
        List.of(ans("3a", EA, 2), ans("3b", FI, 2), ans("3c", SL, 1, TR, 1), ans("3d", ME, 1, CL, 1)),
        List.of(ans("4a", SP, 1, FI, 1), ans("4b", TO, 1, KI, 1), ans("4c", ME, 2), ans("4d", SL, 2)),
        List.of(ans("5a", PS, 2), ans("5b", FI, 2), ans("5c", ED, 2), ans("5d", CO, 1, MI, 1)),
        List.of(ans("6a", EA, 2), ans("6b", TO, 1, GU, 1), ans("6c", SL, 1, TR, 1), ans("6d", KI, 1, PS, 1)),
        List.of(ans("7a", SP, 2), ans("7b", EA, 2), ans("7c", ME, 2), ans("7d", MI, 2)),
        List.of(ans("8a", SP, 1, TO, 1), ans("8b", PS, 2), ans("8c", FI, 1, ED, 1), ans("8d", CO, 1, CL, 1)),
        List.of(ans("9a", AC, 1, WI, 1), ans("9b", NO, 2), ans("9c", RE, 2), ans("9d", CH, 2)),
        List.of(ans("10a", AC, 1, SP, 1), ans("10b", NO, 1, KI, 1), ans("10c", RE, 1, FI, 1), ans("10d", CH, 1, EA, 1)),
        List.of(ans("11a", TR, 2), ans("11b", WI, 2), ans("11c", GU, 2), ans("11d", MI, 2)));

    private final Map<Personality, Integer> score = new EnumMap<>(Personality.class);
    private final Random rng = new Random();
    private int question = 0;
    private boolean picking;
    private Personality result;
    private List<Answer> shuffled;

    public QuizScreen() {
        super(Text.translatable("item.chaossuper.personality_quiz"));
    }

    private boolean canPick() {
        return client != null && client.player != null && (client.player.hasPermissionLevel(2) || ClientState.anyoneCanPick);
    }

    @Override
    protected void init() {
        int cx = width / 2;
        if (picking) {
            Personality[] all = Personality.choosable();
            for (int i = 0; i < all.length; i++) {
                Personality p = all[i];
                int col = i % 2, row = i / 2;
                addDrawableChild(ButtonWidget.builder(Text.translatable(p.key()).formatted(p.color), b -> choose(p, true))
                    .dimensions(cx - 154 + col * 158, 40 + row * 22, 150, 20)
                    .tooltip(Tooltip.of(Text.translatable(p.key() + ".perk"))).build());
            }
            addDrawableChild(ButtonWidget.builder(Text.translatable("quiz.chaossuper.back"), b -> { picking = false; clearAndInit(); })
                .dimensions(cx - 75, height - 28, 150, 20).build());
            return;
        }
        if (result != null) {
            addDrawableChild(ButtonWidget.builder(Text.translatable("quiz.chaossuper.accept").formatted(Formatting.GREEN), b -> choose(result, false))
                .dimensions(cx - 154, height - 52, 150, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.translatable("quiz.chaossuper.retake"), b -> { reset(); clearAndInit(); })
                .dimensions(cx + 4, height - 52, 150, 20).build());
        } else {
            if (shuffled == null) {
                shuffled = new ArrayList<>(QUESTIONS.get(question));
                Collections.shuffle(shuffled, rng);
            }
            for (int i = 0; i < shuffled.size(); i++) {
                Answer a = shuffled.get(i);
                addDrawableChild(ButtonWidget.builder(Text.translatable("quiz.chaossuper.a" + a.key()), b -> answer(a))
                    .dimensions(cx - 160, 92 + i * 24, 320, 20).build());
            }
        }
        if (canPick()) {
            addDrawableChild(ButtonWidget.builder(Text.translatable("quiz.chaossuper.pick").formatted(Formatting.GOLD), b -> { picking = true; clearAndInit(); })
                .dimensions(cx - 75, height - 28, 150, 20).build());
        }
    }

    private void reset() {
        score.clear();
        question = 0;
        result = null;
        shuffled = null;
    }

    private void answer(Answer a) {
        score.merge(a.a(), a.ap(), Integer::sum);
        if (a.b() != null) score.merge(a.b(), a.bp(), Integer::sum);
        question++;
        shuffled = null;
        if (question >= QUESTIONS.size()) {
            int best = -1;
            List<Personality> top = new ArrayList<>();
            for (Map.Entry<Personality, Integer> e : score.entrySet()) {
                if (e.getValue() > best) { best = e.getValue(); top.clear(); }
                if (e.getValue() == best) top.add(e.getKey());
            }
            result = top.get(rng.nextInt(top.size()));
        }
        clearAndInit();
    }

    private void choose(Personality p, boolean direct) {
        ClientPlayNetworking.send(new Net.ChoosePersonalityPayload(p.id, direct));
        close();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, getTitle().copy().formatted(Formatting.BOLD), cx, 10, 0xFFFFD23C);
        if (picking) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("quiz.chaossuper.pick_hint"), cx, 24, 0xFFAAAAAA);
            return;
        }
        Personality now = ClientState.chosenPersonality;
        if (now != Personality.NONE) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("quiz.chaossuper.current", Text.translatable(now.key()).formatted(now.color)),
                cx, 24, 0xFFAAAAAA);
        }
        if (result != null) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("quiz.chaossuper.you_are"), cx, 60, 0xFFFFFFFF);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(cx, 76, 0);
            ctx.getMatrices().scale(2f, 2f, 1f);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable(result.key()).formatted(result.color, Formatting.BOLD), 0, 0, 0xFFFFFFFF);
            ctx.getMatrices().pop();
            List<net.minecraft.text.OrderedText> lines = textRenderer.wrapLines(Text.translatable(result.key() + ".perk"), 300);
            for (int i = 0; i < lines.size(); i++) ctx.drawCenteredTextWithShadow(textRenderer, lines.get(i), cx, 104 + i * 11, 0xFFCCCCCC);
            return;
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("quiz.chaossuper.progress", question + 1, QUESTIONS.size()), cx, 46, 0xFF888888);
        List<net.minecraft.text.OrderedText> q = textRenderer.wrapLines(Text.translatable("quiz.chaossuper.q" + (question + 1)), 320);
        for (int i = 0; i < q.size(); i++) ctx.drawCenteredTextWithShadow(textRenderer, q.get(i), cx, 62 + i * 11, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
