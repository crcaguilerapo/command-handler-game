package org.crcaguilerapo;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.*;

import java.util.*;

public class Game extends ApplicationAdapter {

    private static final float FRAME_DURATION = 0.07f;
    private static final float MOVEMENT_SPEED = 300f;

    // =========================
    // STATE
    // =========================
    private enum State {

        IDLE("sprites/sprite-3-", 4, true, null),
        KEY_1("sprites/sprite-16-", 5, false, IDLE),
        KEY_2("sprites/sprite-17-", 6, false, IDLE),
        KEY_3("sprites/sprite-13-", 4, false, IDLE),
        KEY_4("sprites/sprite-14-", 6, false, IDLE),
        COMBO_1("sprites/sprite-36-", 4, false, IDLE),
        COMBO_2("sprites/sprite-21-", 6, false, IDLE),
        COMBO_3("sprites/sprite-40-", 7, false, IDLE),

        LEFT_END(false, IDLE, "sprites/sprite-8-2.png"),
        LEFT_HOLD(true, LEFT_END, Input.Keys.LEFT, "sprites/sprite-8-3.png"),
        LEFT_START(false, LEFT_HOLD, "sprites/sprite-8-4.png"),

        RIGHT_END(false, IDLE, "sprites/sprite-9-4.png"),
        RIGHT_HOLD(true, RIGHT_END, Input.Keys.RIGHT, "sprites/sprite-9-3.png"),
        RIGHT_START(false, RIGHT_HOLD, "sprites/sprite-9-2.png"),

        UP_END(false, IDLE, "sprites/sprite-7-4.png"),
        UP_HOLD(true, UP_END, Input.Keys.UP, "sprites/sprite-7-3.png"),
        UP_START(false, UP_HOLD, "sprites/sprite-7-2.png"),

        DOWN_END(false, IDLE, "sprites/sprite-7-7.png"),
        DOWN_HOLD(true, DOWN_END, Input.Keys.DOWN, "sprites/sprite-7-6.png"),
        DOWN_START(false, DOWN_HOLD, "sprites/sprite-7-5.png");

        final String prefix;
        final int frameCount;
        final boolean looping;
        final String[] explicitFiles;
        final State nextState;
        final int holdKey;

        State(String prefix, int frameCount, boolean looping, State nextState) {
            this.prefix = prefix;
            this.frameCount = frameCount;
            this.looping = looping;
            this.explicitFiles = null;
            this.nextState = nextState;
            this.holdKey = -1;
        }

        State(boolean looping, State nextState, String... files) {
            this(looping, nextState, -1, files);
        }

        State(boolean looping, State nextState, int holdKey, String... files) {
            this.looping = looping;
            this.explicitFiles = files;
            this.frameCount = files.length;
            this.prefix = null;
            this.nextState = nextState;
            this.holdKey = holdKey;
        }

        public boolean isHold() {
            return holdKey != -1;
        }
    }

    // =========================
    // COMMANDS
    // =========================
    interface Command {}

    static class MoveCommand implements Command {
        final int key;
        final boolean justPressed;
        final boolean pressed;

        MoveCommand(int key, boolean justPressed, boolean pressed) {
            this.key = key;
            this.justPressed = justPressed;
            this.pressed = pressed;
        }
    }

    static class ActionCommand implements Command {
        final int key;
        ActionCommand(int key) { this.key = key; }
    }

    // =========================
    // CONTEXT
    // =========================
    static class GameContext {
        State currentState;
        float stateTimer;

        List<Integer> inputHistory = new ArrayList<>();
        float historyTimer;

        Map<State, Animation<TextureRegion>> animations;

        void changeState(State newState) {
            currentState = newState;
            stateTimer = 0f;
        }
    }

    // =========================
    // COMMAND HANDLER
    // =========================
    interface CommandHandler<C extends Command> {
        boolean canHandle(Command command);
        void handle(C command, GameContext context);
    }

    // =========================
    // ACTION HANDLER
    // =========================
    class ActionHandler implements CommandHandler<ActionCommand> {

        @Override
        public boolean canHandle(Command command) {
            return command instanceof ActionCommand;
        }

        @Override
        public void handle(ActionCommand cmd, GameContext ctx) {

            ctx.inputHistory.add(cmd.key);

            for (ComboDef combo : combos) {
                if (checkCombo(ctx.inputHistory, combo.sequence)) {
                    ctx.inputHistory.clear();
                    ctx.changeState(combo.targetState);
                    return;
                }
            }

            State state = mapKey(cmd.key);
            if (state != null) ctx.changeState(state);
        }

        private State mapKey(int key) {
            switch (key) {
                case Input.Keys.NUM_1: return State.KEY_1;
                case Input.Keys.NUM_2: return State.KEY_2;
                case Input.Keys.NUM_3: return State.KEY_3;
                case Input.Keys.NUM_4: return State.KEY_4;
                default: return null;
            }
        }
    }

    // =========================
    // MOVEMENT HANDLER
    // =========================
    class MovementHandler implements CommandHandler<MoveCommand> {

        @Override
        public boolean canHandle(Command command) {
            return command instanceof MoveCommand;
        }

        @Override
        public void handle(MoveCommand cmd, GameContext ctx) {

            State current = ctx.currentState;

            if (cmd.justPressed) {
                State start = getStart(cmd.key);
                if (start != null) {
                    ctx.changeState(start);
                    return;
                }
            }

            if (cmd.pressed) {
                if (current.isHold() && current.holdKey == cmd.key) return;

                State hold = getHold(cmd.key);
                if (hold != null) ctx.changeState(hold);
                return;
            }

            if (!cmd.pressed && current.isHold() && current.holdKey == cmd.key) {
                ctx.changeState(current.nextState);
            }
        }

        private State getStart(int key) {
            switch (key) {
                case Input.Keys.LEFT: return State.LEFT_START;
                case Input.Keys.RIGHT: return State.RIGHT_START;
                case Input.Keys.UP: return State.UP_START;
                case Input.Keys.DOWN: return State.DOWN_START;
                default: return null;
            }
        }

        private State getHold(int key) {
            switch (key) {
                case Input.Keys.LEFT: return State.LEFT_HOLD;
                case Input.Keys.RIGHT: return State.RIGHT_HOLD;
                case Input.Keys.UP: return State.UP_HOLD;
                case Input.Keys.DOWN: return State.DOWN_HOLD;
                default: return null;
            }
        }
    }

    // =========================
    // COMMAND BUS
    // =========================
    static class CommandBus {
        List<CommandHandler<?>> handlers = new ArrayList<>();

        void register(CommandHandler<?> handler) {
            handlers.add(handler);
        }

        void dispatch(Command cmd, GameContext ctx) {
            for (CommandHandler handler : handlers) {
                if (handler.canHandle(cmd)) {
                    handler.handle(cmd, ctx);
                    return;
                }
            }
        }
    }

    // =========================
    // COMBOS
    // =========================
    static class ComboDef {
        final List<Integer> sequence;
        final State targetState;

        ComboDef(State targetState, Integer... keys) {
            this.targetState = targetState;
            this.sequence = Arrays.asList(keys);
        }
    }

    // =========================
    // GAME
    // =========================
    private SpriteBatch batch;
    private final Map<State, Animation<TextureRegion>> animations = new EnumMap<>(State.class);
    private final List<Texture> texturesToDispose = new ArrayList<>();

    private final List<ComboDef> combos = new ArrayList<>();

    private GameContext context;
    private CommandBus commandBus;

    private float posX, posY;

    @Override
    public void create() {
        batch = new SpriteBatch();

        posX = Gdx.graphics.getWidth() / 2f;
        posY = Gdx.graphics.getHeight() / 2f;

        for (State s : State.values()) loadStateAnimation(s);

        combos.add(new ComboDef(State.COMBO_1, Input.Keys.NUM_1, Input.Keys.NUM_2, Input.Keys.NUM_3, Input.Keys.NUM_4));
        combos.add(new ComboDef(State.COMBO_2, Input.Keys.NUM_4, Input.Keys.NUM_3, Input.Keys.NUM_2, Input.Keys.NUM_1));
        combos.add(new ComboDef(State.COMBO_3, Input.Keys.NUM_1, Input.Keys.NUM_3, Input.Keys.NUM_2, Input.Keys.NUM_4));

        context = new GameContext();
        context.currentState = State.IDLE;
        context.animations = animations;

        commandBus = new CommandBus();
        commandBus.register(new ActionHandler());
        commandBus.register(new MovementHandler());
    }

    private void loadStateAnimation(State state) {
        TextureRegion[] regions = new TextureRegion[state.frameCount];

        for (int i = 0; i < state.frameCount; i++) {
            String path = (state.explicitFiles != null)
                    ? state.explicitFiles[i]
                    : state.prefix + (i + 1) + ".png";

            Texture texture = new Texture(Gdx.files.internal(path));
            regions[i] = new TextureRegion(texture);
            texturesToDispose.add(texture);
        }

        Animation<TextureRegion> anim = new Animation<>(FRAME_DURATION, regions);
        anim.setPlayMode(state.looping ? Animation.PlayMode.LOOP : Animation.PlayMode.NORMAL);
        animations.put(state, anim);
    }

    @Override
    public void render() {
        float dt = Gdx.graphics.getDeltaTime();

        handleInput();
        updateState(dt);
        updatePosition(dt);

        Gdx.gl.glClearColor(0,0,0,1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        Animation<TextureRegion> anim = animations.get(context.currentState);
        TextureRegion frame = anim.getKeyFrame(context.stateTimer, context.currentState.looping);

        batch.begin();
        batch.draw(frame,
                posX - frame.getRegionWidth()/2f,
                posY - frame.getRegionHeight()/2f);
        batch.end();
    }

    private void handleInput() {

        int[] actions = {Input.Keys.NUM_1, Input.Keys.NUM_2, Input.Keys.NUM_3, Input.Keys.NUM_4};
        for (int k : actions) {
            if (Gdx.input.isKeyJustPressed(k)) {
                commandBus.dispatch(new ActionCommand(k), context);
                return;
            }
        }

        int[] moves = {Input.Keys.LEFT, Input.Keys.RIGHT, Input.Keys.UP, Input.Keys.DOWN};
        for (int k : moves) {
            commandBus.dispatch(
                    new MoveCommand(k,
                            Gdx.input.isKeyJustPressed(k),
                            Gdx.input.isKeyPressed(k)),
                    context
            );
        }
    }

    private void updateState(float dt) {
        context.stateTimer += dt;

        State current = context.currentState;

        if (current.isHold()) {
            if (!Gdx.input.isKeyPressed(current.holdKey)) {
                context.changeState(current.nextState);
            }
        } else if (!current.looping &&
                animations.get(current).isAnimationFinished(context.stateTimer)) {

            context.changeState(
                    current.nextState != null ? current.nextState : State.IDLE
            );
        }
    }

    private void updatePosition(float dt) {
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT)) posX -= MOVEMENT_SPEED * dt;
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) posX += MOVEMENT_SPEED * dt;
        if (Gdx.input.isKeyPressed(Input.Keys.UP)) posY += MOVEMENT_SPEED * dt;
        if (Gdx.input.isKeyPressed(Input.Keys.DOWN)) posY -= MOVEMENT_SPEED * dt;
    }

    private boolean checkCombo(List<Integer> history, List<Integer> target) {
        if (history.size() < target.size()) return false;
        return history.subList(history.size()-target.size(), history.size()).equals(target);
    }

    @Override
    public void dispose() {
        batch.dispose();
        texturesToDispose.forEach(Texture::dispose);
    }
}