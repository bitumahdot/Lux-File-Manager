import 'package:flutter/physics.dart';
import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/features/browse/browse_screen.dart';
import 'package:lux_file_manager/features/categories/categories_screen.dart';
import 'package:lux_file_manager/features/home/home_screen.dart';
import 'package:lux_file_manager/features/tools/tools_screen.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';

class LuxShell extends StatefulWidget {
  const LuxShell({super.key, required this.app});
  final LuxAppController app;

  @override
  State<LuxShell> createState() => _LuxShellState();
}

class _LuxShellState extends State<LuxShell> {
  int _tabIndex = 0;
  String? _browseJumpPath;
  int _browseJumpToken = 0;

  void _selectTab(int idx) {
    if (idx == _tabIndex) return;
    widget.app.hapticTick();
    setState(() => _tabIndex = idx);
  }

  void _openFolderInBrowse(String path) {
    setState(() {
      _browseJumpPath = path;
      _browseJumpToken++;
      _tabIndex = 1;
    });
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final pages = [
      HomeScreen(
        app: widget.app,
        onOpenFolder: _openFolderInBrowse,
        onOpenTab: _selectTab,
      ),
      BrowseScreen(
        app: widget.app,
        jumpPath: _browseJumpPath,
        jumpToken: _browseJumpToken,
      ),
      CategoriesScreen(
        app: widget.app,
        onOpenFolder: _openFolderInBrowse,
      ),
      ToolsScreen(
        app: widget.app,
        onOpenFolder: _openFolderInBrowse,
      ),
    ];

    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        bottom: false,
        child: Stack(
          children: [
            IndexedStack(
              index: _tabIndex,
              children: pages.map((p) => RepaintBoundary(child: p)).toList(),
            ),
            Positioned(
              left: 0,
              right: 0,
              bottom: 0,
              child: SafeArea(
                top: false,
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    ListenableBuilder(
                      listenable: widget.app,
                      builder: (context, _) {
                        final audio = widget.app.audio;
                        if (!audio.active) return const SizedBox.shrink();
                        return _MiniAudioCapsule(
                          app: widget.app,
                          audio: audio,
                          onToggle: widget.app.toggleAudio,
                          onClose: widget.app.stopAudio,
                        );
                      },
                    ),
                    _FloatingPillNavBar(
                      selectedIndex: _tabIndex,
                      reduceMotion: widget.app.reduceMotion,
                      onSelect: _selectTab,
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _FloatingPillNavBar extends StatefulWidget {
  const _FloatingPillNavBar({
    required this.selectedIndex,
    required this.reduceMotion,
    required this.onSelect,
  });

  final int selectedIndex;
  final bool reduceMotion;
  final ValueChanged<int> onSelect;

  static const _items = [
    (Icons.schedule_outlined, Icons.schedule_rounded, 'Recents'),
    (Icons.folder_outlined, Icons.folder_rounded, 'Browse'),
    (Icons.grid_view_outlined, Icons.grid_view_rounded, 'Library'),
    (Icons.tune_outlined, Icons.tune_rounded, 'Tools'),
  ];

  @override
  State<_FloatingPillNavBar> createState() => _FloatingPillNavBarState();
}

class _FloatingPillNavBarState extends State<_FloatingPillNavBar> with SingleTickerProviderStateMixin {
  late final AnimationController _slide = AnimationController.unbounded(vsync: this, value: widget.selectedIndex.toDouble());

  @override
  void didUpdateWidget(covariant _FloatingPillNavBar oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.selectedIndex != widget.selectedIndex) {
      if (widget.reduceMotion || (MediaQuery.maybeDisableAnimationsOf(context) ?? false)) {
        _slide.value = widget.selectedIndex.toDouble();
      } else {
        final sim = SpringSimulation(LuxMotion.pillSpring, _slide.value, widget.selectedIndex.toDouble(), 0.0);
        _slide.animateWith(sim);
      }
    }
  }

  @override
  void dispose() {
    _slide.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return RepaintBoundary(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(22, 6, 22, 14),
        child: Container(
          height: 62,
          padding: const EdgeInsets.all(4),
          decoration: BoxDecoration(
            color: c.navSurface,
            borderRadius: BorderRadius.circular(32),
            border: Border.all(color: c.navBorder, width: 0.6),
            boxShadow: c.isDark
                ? const []
                : const [BoxShadow(color: Color(0x14000000), blurRadius: 18, offset: Offset(0, 6))],
          ),
          child: LayoutBuilder(
            builder: (context, constraints) {
              final itemW = constraints.maxWidth / _FloatingPillNavBar._items.length;
              return Stack(
                children: [
                  AnimatedBuilder(
                    animation: _slide,
                    builder: (context, child) => Transform.translate(
                      offset: Offset(itemW * _slide.value, 0),
                      child: child,
                    ),
                    child: Container(
                      width: itemW,
                      height: double.infinity,
                      decoration: BoxDecoration(
                        color: c.navIndicator,
                        borderRadius: BorderRadius.circular(28),
                      ),
                    ),
                  ),
                  Row(
                    children: List.generate(_FloatingPillNavBar._items.length, (i) {
                      final (offIcon, onIcon, label) = _FloatingPillNavBar._items[i];
                      final selected = i == widget.selectedIndex;
                      final tint = selected ? c.accent : c.inkSecondary;
                      return Expanded(
                        child: LuxPressable(
                          onTap: () => widget.onSelect(i),
                          pressedScale: 0.92,
                          child: Column(
                            mainAxisAlignment: MainAxisAlignment.center,
                            children: [
                              Icon(selected ? onIcon : offIcon, size: 21, color: tint),
                              const SizedBox(height: 2),
                              Text(
                                label,
                                style: TextStyle(
                                  fontSize: 10.5,
                                  fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
                                  color: tint,
                                ),
                              ),
                            ],
                          ),
                        ),
                      );
                    }),
                  ),
                ],
              );
            },
          ),
        ),
      ),
    );
  }
}

class _MiniAudioCapsule extends StatelessWidget {
  const _MiniAudioCapsule({required this.app, required this.audio, required this.onToggle, required this.onClose});
  final LuxAppController app;
  final AudioState audio;
  final VoidCallback onToggle;
  final VoidCallback onClose;

  void _openSheet(BuildContext context) {
    final c = LuxTheme.of(context);
    const speeds = [0.75, 1.0, 1.25, 1.5, 2.0];
    showModalBottomSheet<void>(
      context: context,
      backgroundColor: c.surface,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(28))),
      builder: (ctx) => ListenableBuilder(
        listenable: app,
        builder: (ctx, _) {
          final st = app.audio;
          final dur = st.durationMs > 0 ? st.durationMs.toDouble() : 1.0;
          final pos = st.positionMs.clamp(0, st.durationMs > 0 ? st.durationMs : 1).toDouble();
          return SafeArea(
            child: Padding(
              padding: const EdgeInsets.fromLTRB(22, 12, 22, 24),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Container(width: 36, height: 4, decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(2))),
                  const SizedBox(height: 18),
                  Container(
                    width: 64,
                    height: 64,
                    decoration: BoxDecoration(color: c.berry.withValues(alpha: 0.14), borderRadius: BorderRadius.circular(20)),
                    child: Icon(Icons.graphic_eq_rounded, size: 32, color: c.berry),
                  ),
                  const SizedBox(height: 12),
                  Text(st.title, maxLines: 1, overflow: TextOverflow.ellipsis, style: Theme.of(ctx).textTheme.titleMedium),
                  const SizedBox(height: 4),
                  Text('${LuxFormat.duration(st.positionMs)} / ${LuxFormat.duration(st.durationMs)}', style: TextStyle(fontSize: 12.5, color: c.inkSecondary)),
                  const SizedBox(height: 10),
                  Slider(
                    value: pos.clamp(0.0, dur),
                    min: 0.0,
                    max: dur,
                    activeColor: c.accent,
                    onChanged: st.durationMs > 0 ? (v) => app.seekAudio(v.round()) : null,
                  ),
                  const SizedBox(height: 6),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      IconButton(
                        icon: Icon(Icons.replay_10_rounded, color: c.inkPrimary),
                        onPressed: () => app.seekAudio((st.positionMs - 10000).clamp(0, st.durationMs)),
                      ),
                      const SizedBox(width: 12),
                      FilledButton.tonal(
                        onPressed: app.toggleAudio,
                        child: Icon(st.isPlaying ? Icons.pause_rounded : Icons.play_arrow_rounded, size: 28),
                      ),
                      const SizedBox(width: 12),
                      IconButton(
                        icon: Icon(Icons.forward_10_rounded, color: c.inkPrimary),
                        onPressed: () => app.seekAudio((st.positionMs + 10000).clamp(0, st.durationMs)),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    children: speeds.map((s) {
                      final active = (st.speed - s).abs() < 0.05;
                      return ChoiceChip(
                        label: Text('${s}x'),
                        selected: active,
                        onSelected: (_) => app.setAudioSpeed(s),
                      );
                    }).toList(),
                  ),
                ],
              ),
            ),
          );
        },
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(22, 0, 22, 4),
      child: GestureDetector(
        onTap: () => _openSheet(context),
        child: Container(
          decoration: BoxDecoration(
            color: c.navSurface,
            borderRadius: BorderRadius.circular(22),
            border: Border.all(color: c.navBorder, width: 0.5),
          ),
          child: ClipRRect(
            borderRadius: BorderRadius.circular(22),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                  child: Row(
                    children: [
                      Container(
                        width: 36,
                        height: 36,
                        decoration: BoxDecoration(color: c.berry.withValues(alpha: 0.12), borderRadius: BorderRadius.circular(10)),
                        child: Icon(Icons.graphic_eq_rounded, size: 19, color: c.berry),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(audio.title, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary)),
                            Text('${LuxFormat.duration(audio.positionMs)} / ${LuxFormat.duration(audio.durationMs)}', style: TextStyle(fontSize: 11, color: c.inkSecondary)),
                          ],
                        ),
                      ),
                      IconButton(
                        onPressed: onToggle,
                        visualDensity: VisualDensity.compact,
                        icon: Icon(audio.isPlaying ? Icons.pause_rounded : Icons.play_arrow_rounded, color: c.inkPrimary),
                      ),
                      IconButton(
                        onPressed: onClose,
                        visualDensity: VisualDensity.compact,
                        icon: Icon(Icons.close_rounded, size: 18, color: c.inkSecondary),
                      ),
                    ],
                  ),
                ),
                LinearProgressIndicator(
                  value: audio.progress,
                  minHeight: 2,
                  color: c.accent,
                  backgroundColor: Colors.transparent,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
