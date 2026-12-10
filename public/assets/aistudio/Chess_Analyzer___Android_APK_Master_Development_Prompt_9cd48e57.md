# PROJECT: CHESS ANALYZER
### Your Personal AI Chess Coach

Act as an expert Android developer, chess-engine developer, UI/UX designer, and animation specialist.

Build a complete, production-quality Android application named **Chess Analyzer**.

The application should provide a chess game review experience inspired by Chess.com's Game Review, with an animated 2D anime-style chess coach who explains the game using voice.

IMPORTANT:
- Build a REAL Android application.
- Final deliverable must be an installable APK.
- Do not build a website or PWA.
- Do not deliver only a UI prototype.
- All core features must work.
- Do not use fake chess analysis.
- Do not require paid APIs for core functionality.

# 1. ANDROID TECHNOLOGY

Use:

- Kotlin
- Jetpack Compose
- Material 3
- Android Navigation
- Stockfish chess engine
- chesslib or another reliable PGN parsing library
- Android TextToSpeech
- Room Database
- Android Storage Access Framework
- Coroutines
- Android Canvas or Compose graphics for chessboard rendering.

Use a modular architecture with clean separation between UI, chess engine, PGN processing, and game analysis.

Minimum Android version: Android 8.0.

# 2. APP DESIGN

Create a premium dark-themed interface.

Visual style:
- Black and dark navy backgrounds.
- Neon blue and purple highlights.
- Glassmorphism cards.
- Smooth transitions.
- Glowing borders.
- Modern typography.
- Professional animations.

The application should feel like a premium chess platform.

App name: Chess Analyzer.

Logo: A futuristic glowing chess knight.

# 3. HOME DASHBOARD

Create a dashboard containing:

- Welcome screen.
- Upload PGN button.
- Recent games.
- Total games analysed.
- Average accuracy.
- Best accuracy.
- Performance statistics.

Allow users to select PGN files through Android's file picker.

Support:
- Standard PGN.
- Multiple games in one PGN file.
- Player names.
- Event information.
- Game result.
- Move history.
- PGN comments and variations where supported.

Validate files before processing.

# 4. INTERACTIVE CHESSBOARD

Create a fully functional chessboard.

Features:
- 8×8 board.
- White and black pieces.
- Drag-and-drop movement.
- Tap-to-move.
- Legal move validation.
- Last-move highlighting.
- Legal destination highlighting.
- Check highlighting.
- Checkmate detection.
- Board flipping.
- Coordinates.

The chessboard must reconstruct the uploaded PGN accurately.

Move controls:
- First move.
- Previous move.
- Next move.
- Last move.
- Autoplay.
- Pause.

# 5. STOCKFISH ENGINE

Integrate a genuine Stockfish engine for Android.

Requirements:

- Local engine execution.
- No paid chess-analysis API.
- Position evaluation.
- Best move calculation.
- Principal variations.
- Centipawn evaluation.
- Mate detection.
- Configurable search depth.
- Analysis progress.
- Background processing.

Never generate fake evaluations.

The app must remain responsive during analysis.

Handle engine loading and execution errors.

# 6. GAME REVIEW SYSTEM

Analyse the complete uploaded game.

Classify moves into:

- Brilliant (!!)
- Great (!)
- Best
- Excellent
- Good
- Book
- Inaccuracy (?!)
- Mistake (?)
- Blunder (??)
- Missed Win

Use actual engine evaluations and position context.

Implement configurable classification thresholds.

Do not simply classify every move that differs from the engine's first choice as a mistake.

# 7. ACCURACY SYSTEM

Calculate separate accuracy percentages for White and Black.

Use:
- Engine evaluations.
- Evaluation loss.
- Position context.
- Winning and losing positions.
- Mate scores.

Display:

- White accuracy.
- Black accuracy.
- Brilliant moves.
- Great moves.
- Best moves.
- Inaccuracies.
- Mistakes.
- Blunders.

Do not use randomly generated accuracy values.

# 8. 2D ANIME CHESS COACH

THIS IS A CORE FEATURE.

Create an attractive 2D anime-style male chess coach.

Character appearance:
- Friendly young male anime character.
- Dark hoodie.
- Blue glowing chess-knight logo.
- Expressive eyes.
- Professional appearance.
- Transparent background.

Place the character on the right side of the game review screen.

Expressions:
- Happy.
- Excited.
- Surprised.
- Thinking.
- Confused.
- Disappointed.
- Neutral.

Animations:
- Mouth movement while speaking.
- Eye blinking.
- Head movement.
- Idle animation.
- Expression transitions.

Use lightweight animations.

Do not use a static image as the entire animation system.

# 9. TALKING COACH AND VOICE

Use Android TextToSpeech.

Features:

- Automatic narration.
- Play and pause.
- Stop.
- Replay.
- Speaking speed control.
- Voice selection where supported.
- Text subtitles.
- Automatic move-by-move explanations.

The coach must explain:

1. What the player played.
2. Whether the move was good or bad.
3. What the best alternative was.
4. Why the alternative was stronger.
5. What tactical or positional consequence occurred.

Example:

"Wait! This move allows your opponent to win a pawn. You should have played Knight to d5 to maintain your advantage."

Generate explanations from actual engine analysis.

Never invent chess tactics.

# 10. GAME REVIEW SCREEN

Create three main sections.

LEFT:
- Interactive chessboard.
- Evaluation bar.

CENTER:
- Move list.
- Move classifications.
- Best move.
- Engine evaluation.

RIGHT:
- Animated anime coach.
- Speech bubble.
- Voice controls.

BOTTOM:
- Move timeline.
- Navigation controls.
- Game summary.

When selecting a move, update all relevant sections.

Add an automatic review mode in which the coach explains the game move by move.

# 11. GAME SUMMARY

After analysis, display:

- Game result.
- Total moves.
- White accuracy.
- Black accuracy.
- Brilliant moves.
- Great moves.
- Best moves.
- Inaccuracies.
- Mistakes.
- Blunders.
- Missed wins.

Generate a natural-language summary based on actual analysis.

# 12. ADVANCED ANALYSIS

Add an advanced analysis screen.

Features:
- Interactive board.
- Multiple engine lines.
- Evaluation graph.
- Engine depth.
- Best continuation.
- Alternative move exploration.
- Move arrows.
- Position analysis.

Allow users to explore temporary variations without modifying the original game.

# 13. GAME HISTORY

Use Room Database.

Save:
- Original PGN.
- Player names.
- Date.
- Result.
- Accuracy.
- Move classifications.
- Analysis summary.

Features:
- Open previous reviews.
- Delete games.
- Search games.
- Sort by date.
- Export PGN.
- Export analysis JSON.

# 14. SETTINGS

Include:

- Dark/light mode.
- Board themes.
- Piece themes.
- Coach voice.
- Coach speed.
- Auto narration.
- Engine depth.
- Clear game history.
- App information.

# 15. PERFORMANCE

Requirements:

- Efficient Stockfish integration.
- Background engine processing.
- No UI freezing.
- Memory management.
- Handle large PGN files.
- Handle invalid PGN files.
- Handle interrupted analysis.
- Save analysis progress when practical.
- Work offline for core functionality.

# 16. DEVELOPMENT PHASES

Build the project in these stages.

PHASE 1:
Create Android project, navigation, dashboard and PGN upload.

PHASE 2:
Implement PGN parser and interactive chessboard.

PHASE 3:
Integrate Stockfish.

PHASE 4:
Implement move classification and accuracy.

PHASE 5:
Create animated 2D chess coach.

PHASE 6:
Implement voice narration and intelligent explanations.

PHASE 7:
Create game history and advanced analysis.

PHASE 8:
Test the entire application and fix bugs.

# 17. APK DELIVERY

This is mandatory.

Deliver:

1. Complete Android Studio project.
2. All Kotlin source files.
3. Gradle configuration.
4. Required assets.
5. Stockfish integration.
6. README with build instructions.
7. Debug APK.
8. Release APK configuration.

If the development environment cannot build an APK directly, configure GitHub Actions to build the APK automatically.

Provide clear installation instructions.

Do not claim that an APK has been generated unless the file actually exists.

# FINAL INSTRUCTION

Build Chess Analyzer as a real Android chess-analysis application.

The final experience should feel like having a personal chess coach who watches the entire game, understands every important move, and explains mistakes and brilliant ideas through an animated talking character.

Prioritize actual chess-engine accuracy, smooth Android performance, beautiful design, and useful educational explanations.

Start implementing the project immediately. Do not stop after generating the UI. Continue until the core application is functional.