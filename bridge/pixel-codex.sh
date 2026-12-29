# Start the paired Pixel Codex service in interactive Termux login shells.
case $- in
  *i*) if [ -x "$HOME/.local/lib/pixel-codex/control" ]; then
         "$HOME/.local/lib/pixel-codex/control" start
       fi ;;
esac
