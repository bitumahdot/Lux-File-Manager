import 'dart:math' as math;

enum LuxThemeMode { light, dark, system }

enum FileSortBy { name, size, date, type }

class LuxFile {
  const LuxFile({
    required this.id,
    required this.name,
    required this.path,
    required this.uriString,
    required this.parentPath,
    required this.isDirectory,
    required this.sizeBytes,
    required this.lastModifiedMillis,
    required this.mimeType,
    required this.extension,
    required this.category,
    this.childCount = 0,
    this.isHidden = false,
    this.isFavorite = false,
    this.isSafUri = false,
  });

  final String id;
  final String name;
  final String path;
  final String uriString;
  final String parentPath;
  final bool isDirectory;
  final int sizeBytes;
  final int lastModifiedMillis;
  final String mimeType;
  final String extension;
  final String category;
  final int childCount;
  final bool isHidden;
  final bool isFavorite;
  final bool isSafUri;

  bool get isImage => const {'jpg', 'jpeg', 'png', 'webp', 'gif', 'bmp', 'heic', 'heif', 'avif'}.contains(extension);
  bool get isVideo => const {'mp4', 'mkv', 'avi', 'mov', 'webm', '3gp', 'm4v', 'ts', 'flv', 'wmv'}.contains(extension);
  bool get isAudio => const {'mp3', 'wav', 'flac', 'aac', 'ogg', 'opus', 'm4a', 'wma', 'amr'}.contains(extension);
  bool get isPdf => extension == 'pdf';
  bool get isArchive => const {'zip', '7z', 'rar', 'tar', 'gz', 'tgz', 'bz2', 'xz', 'jar'}.contains(extension);

  LuxFile copyWith({bool? isFavorite}) => LuxFile(
    id: id,
    name: name,
    path: path,
    uriString: uriString,
    parentPath: parentPath,
    isDirectory: isDirectory,
    sizeBytes: sizeBytes,
    lastModifiedMillis: lastModifiedMillis,
    mimeType: mimeType,
    extension: extension,
    category: category,
    childCount: childCount,
    isHidden: isHidden,
    isFavorite: isFavorite ?? this.isFavorite,
    isSafUri: isSafUri,
  );

  Map<String, dynamic> toMap() => {
    'id': id,
    'name': name,
    'path': path,
    'uriString': uriString,
    'parentPath': parentPath,
    'isDirectory': isDirectory,
    'sizeBytes': sizeBytes,
    'lastModifiedMillis': lastModifiedMillis,
    'mimeType': mimeType,
    'extension': extension,
    'category': category,
    'childCount': childCount,
    'isHidden': isHidden,
    'isFavorite': isFavorite,
    'isSafUri': isSafUri,
  };

  factory LuxFile.fromMap(Map<Object?, Object?> map) {
    final name = (map['name'] as String?) ?? '';
    final path = (map['path'] as String?) ?? '';
    final dot = name.lastIndexOf('.');
    final ext = (map['extension'] as String?) ??
        (dot > 0 && dot < name.length - 1 ? name.substring(dot + 1).toLowerCase() : '');
    return LuxFile(
      id: (map['id'] as String?) ?? path,
      name: name,
      path: path,
      uriString: (map['uriString'] as String?) ?? '',
      parentPath: (map['parentPath'] as String?) ?? '',
      isDirectory: (map['isDirectory'] as bool?) ?? false,
      sizeBytes: (map['sizeBytes'] as num?)?.toInt() ?? 0,
      lastModifiedMillis: (map['lastModifiedMillis'] as num?)?.toInt() ?? 0,
      mimeType: (map['mimeType'] as String?) ?? 'application/octet-stream',
      extension: ext,
      category: (map['category'] as String?) ?? 'OTHER',
      childCount: (map['childCount'] as num?)?.toInt() ?? 0,
      isHidden: (map['isHidden'] as bool?) ?? name.startsWith('.'),
      isFavorite: (map['isFavorite'] as bool?) ?? false,
      isSafUri: (map['isSafUri'] as bool?) ?? false,
    );
  }
}

class LuxVolume {
  const LuxVolume({
    required this.id,
    required this.label,
    required this.path,
    required this.totalBytes,
    required this.freeBytes,
    required this.usedBytes,
    required this.type,
  });

  final String id;
  final String label;
  final String path;
  final int totalBytes;
  final int freeBytes;
  final int usedBytes;
  final String type;

  double get usedFraction => totalBytes > 0 ? (usedBytes / totalBytes).clamp(0.0, 1.0) : 0.0;

  factory LuxVolume.fromMap(Map<Object?, Object?> map) => LuxVolume(
    id: (map['id'] as String?) ?? 'internal',
    label: (map['label'] as String?) ?? 'Internal Storage',
    path: (map['path'] as String?) ?? '/storage/emulated/0',
    totalBytes: (map['totalBytes'] as num?)?.toInt() ?? 0,
    freeBytes: (map['freeBytes'] as num?)?.toInt() ?? 0,
    usedBytes: (map['usedBytes'] as num?)?.toInt() ?? 0,
    type: (map['type'] as String?) ?? 'INTERNAL',
  );
}

class ShizukuStatus {
  const ShizukuStatus({
    this.status = 'STOPPED',
    this.label = 'Checking Shizuku...',
    this.installed = false,
    this.running = false,
    this.permissionGranted = false,
    this.serviceBound = false,
    this.version = -1,
    this.uid = -1,
    this.isShellMode = false,
    this.isRootMode = false,
  });

  final String status;
  final String label;
  final bool installed;
  final bool running;
  final bool permissionGranted;
  final bool serviceBound;
  final int version;
  final int uid;
  final bool isShellMode;
  final bool isRootMode;

  bool get isReady => running && permissionGranted;

  factory ShizukuStatus.fromMap(Map<Object?, Object?> map) => ShizukuStatus(
    status: (map['status'] as String?) ?? 'STOPPED',
    label: (map['label'] as String?) ?? 'Unavailable',
    installed: (map['installed'] as bool?) ?? false,
    running: (map['running'] as bool?) ?? false,
    permissionGranted: (map['permissionGranted'] as bool?) ?? false,
    serviceBound: (map['serviceBound'] as bool?) ?? false,
    version: (map['version'] as num?)?.toInt() ?? -1,
    uid: (map['uid'] as num?)?.toInt() ?? -1,
    isShellMode: (map['isShellMode'] as bool?) ?? false,
    isRootMode: (map['isRootMode'] as bool?) ?? false,
  );
}

class AudioState {
  const AudioState({
    this.active = false,
    this.isPlaying = false,
    this.title = '',
    this.path = '',
    this.positionMs = 0,
    this.durationMs = 0,
    this.speed = 1.0,
  });

  final bool active;
  final bool isPlaying;
  final String title;
  final String path;
  final int positionMs;
  final int durationMs;
  final double speed;

  double get progress => durationMs > 0 ? (positionMs / durationMs).clamp(0.0, 1.0) : 0.0;

  factory AudioState.fromMap(Map<Object?, Object?> map) => AudioState(
    active: (map['active'] as bool?) ?? false,
    isPlaying: (map['isPlaying'] as bool?) ?? false,
    title: (map['title'] as String?) ?? '',
    path: (map['path'] as String?) ?? '',
    positionMs: (map['positionMs'] as num?)?.toInt() ?? 0,
    durationMs: (map['durationMs'] as num?)?.toInt() ?? 0,
    speed: (map['speed'] as num?)?.toDouble() ?? 1.0,
  );
}

class LuxFormat {
  static String bytes(int b) {
    if (b <= 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    var val = b.toDouble();
    var idx = 0;
    while (val >= 1024 && idx < units.length - 1) {
      val /= 1024;
      idx++;
    }
    return idx == 0 || val >= 100 ? '${val.round()} ${units[idx]}' : '${val.toStringAsFixed(1)} ${units[idx]}';
  }

  static String relativeDate(int millis) {
    if (millis <= 0) return 'Unknown';
    final dt = DateTime.fromMillisecondsSinceEpoch(millis);
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final target = DateTime(dt.year, dt.month, dt.day);
    final diff = today.difference(target).inDays;
    if (diff == 0) {
      final h = dt.hour % 12 == 0 ? 12 : dt.hour % 12;
      final m = dt.minute.toString().padLeft(2, '0');
      final ap = dt.hour < 12 ? 'AM' : 'PM';
      return 'Today, $h:$m $ap';
    }
    if (diff == 1) return 'Yesterday';
    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    if (dt.year == now.year) return '${months[dt.month - 1]} ${dt.day}';
    return '${months[dt.month - 1]} ${dt.day}, ${dt.year}';
  }

  static String duration(int ms) {
    if (ms <= 0) return '0:00';
    final total = math.max(0, ms ~/ 1000);
    final h = total ~/ 3600;
    final m = (total % 3600) ~/ 60;
    final s = total % 60;
    if (h > 0) return '$h:${m.toString().padLeft(2, '0')}:${s.toString().padLeft(2, '0')}';
    return '$m:${s.toString().padLeft(2, '0')}';
  }

  static String bucket(int millis) {
    if (millis <= 0) return 'Older';
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final dt = DateTime.fromMillisecondsSinceEpoch(millis);
    final diff = today.difference(DateTime(dt.year, dt.month, dt.day)).inDays;
    if (diff <= 0) return 'Today';
    if (diff == 1) return 'Yesterday';
    if (diff < 7) return 'This Week';
    if (diff < 30) return 'This Month';
    return 'Older';
  }

  static List<LuxFile> sortFiles(List<LuxFile> items, FileSortBy by, bool ascending) {
    final copy = List<LuxFile>.from(items);
    copy.sort((a, b) {
      if (a.isDirectory != b.isDirectory) return a.isDirectory ? -1 : 1;
      int cmp;
      switch (by) {
        case FileSortBy.name:
          cmp = a.name.toLowerCase().compareTo(b.name.toLowerCase());
        case FileSortBy.size:
          cmp = a.sizeBytes.compareTo(b.sizeBytes);
        case FileSortBy.date:
          cmp = a.lastModifiedMillis.compareTo(b.lastModifiedMillis);
        case FileSortBy.type:
          cmp = a.extension.compareTo(b.extension);
      }
      if (cmp == 0) cmp = a.name.toLowerCase().compareTo(b.name.toLowerCase());
      return ascending ? cmp : -cmp;
    });
    return copy;
  }
}
