#!/bin/zsh
# The mock server's "ZZ Audio test" channels: the same picture with different sound. Usage: make_audio_streams.sh [seconds] [dir]
# xtream_server.py paces live files as 90 s long, so keep the default.
DUR=${1:-90}
DIR=${2:-${0:A:h}/xtream/audio}
mkdir -p "$DIR" && cd "$DIR" || exit 1
V=(-f lavfi -i "testsrc2=size=1280x720:rate=25")
S=(-f lavfi -i "sine=frequency=440:sample_rate=48000")
A51=(-f lavfi -i "aevalsrc=0.2*sin(2*PI*440*t)|0.2*sin(2*PI*550*t)|0.2*sin(2*PI*660*t)|0.2*sin(2*PI*80*t)|0.2*sin(2*PI*770*t)|0.2*sin(2*PI*880*t):s=48000:c=5.1")
VO=(-c:v libx264 -preset veryfast -g 50 -pix_fmt yuv420p -b:v 500k -maxrate 700k -bufsize 1M)
T=(-t $DUR -metadata:s:a:0 language=spa)
mk() { out=$1; shift; ffmpeg -hide_banner -loglevel error -y "$@" "$out" && echo "ok $out" || echo "FAIL $out"; }

mk aac.ts          "${V[@]}" "${S[@]}"   "${VO[@]}" -c:a aac  -b:a 128k -ac 2 "${T[@]}"
mk mp2.ts          "${V[@]}" "${S[@]}"   "${VO[@]}" -c:a mp2  -b:a 192k -ac 2 "${T[@]}" -mpegts_flags system_b
mk ac3_51.ts       "${V[@]}" "${A51[@]}" "${VO[@]}" -c:a ac3  -b:a 384k "${T[@]}"
mk ac3_51_dvb.ts   "${V[@]}" "${A51[@]}" "${VO[@]}" -c:a ac3  -b:a 384k "${T[@]}" -mpegts_flags system_b
mk ac3_20.ts       "${V[@]}" "${S[@]}"   "${VO[@]}" -c:a ac3  -b:a 192k -ac 2 "${T[@]}"
mk eac3_51.ts      "${V[@]}" "${A51[@]}" "${VO[@]}" -c:a eac3 -b:a 256k "${T[@]}"
mk dts_51.ts       "${V[@]}" "${A51[@]}" "${VO[@]}" -c:a dca  -strict -2 -b:a 768k "${T[@]}"
# As streamed live, with no index at the end to seek to: the server ignores byte ranges on live channels.
mk dts_51.mkv      "${V[@]}" "${A51[@]}" "${VO[@]}" -c:a dca  -strict -2 -b:a 768k "${T[@]}" -live 1
# Sound no decoder here plays (Media3 reads ADPCM in Matroska as an unknown format), to show a lone unsupported track.
mk unsupported.mkv "${V[@]}" "${S[@]}"   "${VO[@]}" -c:a adpcm_ima_wav -ac 2 "${T[@]}" -live 1
mk mp2_plus_ac3.ts "${V[@]}" "${S[@]}" "${A51[@]}" -map 0:v -map 1:a -map 2:a "${VO[@]}" \
  -c:a:0 mp2 -b:a:0 192k -ac:a:0 2 -c:a:1 ac3 -b:a:1 384k -t $DUR \
  -metadata:s:a:0 language=spa -metadata:s:a:1 language=eng -mpegts_flags system_b
