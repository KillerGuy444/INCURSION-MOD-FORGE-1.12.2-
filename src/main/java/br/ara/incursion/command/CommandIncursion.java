package br.ara.incursion.command;

import br.ara.incursion.config.IncursionConfig;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.server.IncursionManager;
import br.ara.incursion.util.RealityCode;
import br.ara.incursion.util.TimeParser;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CommandIncursion extends CommandBase {
    private static final String USAGE =
            "/Incursion <realidade1> <realidade2> <tempo> | /Incursion [tempo] | cancel | status | force | reload | reset";

    @Override
    public String getName() {
        return "Incursion";
    }

    @Override
    public List<String> getAliases() {
        return Collections.singletonList("incursion");
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return USAGE;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String sub = args.length == 1 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
        IncursionState state = IncursionManager.state();
        switch (sub) {
            case "status":
                if (!IncursionManager.active()) {
                    long days = IncursionManager.daysUntilAuto();
                    reply(sender, "Nenhuma incursão em andamento."
                            + (days < 0 ? "" : " Próxima automática em " + days + " dia(s)."));
                } else if (state.phase == IncursionState.Phase.CINEMATIC) {
                    reply(sender, title(state) + " - colisão em andamento.");
                } else {
                    reply(sender, title(state) + " - restam " + TimeParser.format(Math.max(0, (state.remainingTicks + 19) / 20)));
                }
                return;
            case "reset":
                IncursionManager.unlock();
                reply(sender, "Incursões liberadas novamente (modo de teste).");
                return;
            case "cancel":
                requireActive();
                IncursionManager.cancel();
                reply(sender, "Incursão cancelada.");
                return;
            case "force":
                if (!IncursionManager.active()) {
                    IncursionConfig c = IncursionConfig.get();
                    start(sender, c.defaultRealityA, c.defaultRealityB, c.defaultDuration);
                }
                IncursionManager.force();
                return;
            case "reload":
                String error = IncursionConfig.reload();
                if (error != null) {
                    throw new CommandException(error);
                }
                IncursionManager.refreshVisuals();
                reply(sender, "Configuração recarregada.");
                return;
            default:
                break;
        }
        IncursionConfig config = IncursionConfig.get();
        if (args.length == 3) {
            start(sender, args[0], args[1], args[2]);
        } else if (args.length <= 1) {
            start(sender, config.defaultRealityA, config.defaultRealityB,
                    args.length == 1 ? args[0] : config.defaultDuration);
        } else {
            throw new CommandException(USAGE);
        }
    }

    private void start(ICommandSender sender, String a, String b, String time) throws CommandException {
        if (IncursionManager.active()) {
            throw new CommandException("Já existe uma incursão. Use /Incursion cancel.");
        }
        if (IncursionManager.locked()) {
            throw new CommandException("O Mundo Bélico não sofre incursões. Para testar: /Incursion reset");
        }
        try {
            String codeA = RealityCode.display(a);
            String codeB = RealityCode.display(b);
            IncursionManager.start(codeA, codeB, TimeParser.parseSeconds(time));
            reply(sender, title(IncursionManager.state()) + " iniciada.");
        } catch (IllegalArgumentException e) {
            throw new CommandException(e.getMessage());
        }
    }

    private void requireActive() throws CommandException {
        if (!IncursionManager.active()) {
            throw new CommandException("Nenhuma incursão em andamento.");
        }
    }

    private static String title(IncursionState s) {
        return "Incursion " + s.codeA + " e " + s.codeB;
    }

    private static void reply(ICommandSender sender, String text) {
        sender.sendMessage(new TextComponentString(text));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(IncursionConfig.get().realities.keySet());
            Collections.addAll(options, "cancel", "status", "force", "reload", "reset");
            return getListOfStringsMatchingLastWord(args, options);
        }
        if (args.length == 2) {
            return getListOfStringsMatchingLastWord(args, IncursionConfig.get().realities.keySet());
        }
        if (args.length == 3) {
            return getListOfStringsMatchingLastWord(args, "30s", "5m", "1h30m");
        }
        return Collections.emptyList();
    }
}
