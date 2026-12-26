package dev.minigames.panel;

import com.google.gson.*;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.*;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.quic.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Client for the e4mc relay (https://e4mc.link, MIT licensed). The relay hands out a public address and opens one QUIC
 * stream per player, which is piped to the local server. Players need nothing but the address.
 */
final class E4mc implements Link {
    private static final String BROKER = "https://broker.e4mc.link/getBestRelay";
    private final Consumer<String> log;
    private final Runnable changed;
    private EventLoopGroup group;
    private volatile boolean running;
    private volatile String host;
    private int failures;

    E4mc(Consumer<String> log, Runnable changed) { this.log = log; this.changed = changed; }
    @Override public boolean running() { return running; }
    @Override public boolean connected() { return host != null; }
    @Override public String host() { return host; }

    @Override public synchronized void start() {
        if (running) return;
        running = true;
        failures = 0;
        group = new MultiThreadIoEventLoopGroup(2, NioIoHandler.newFactory());
        changed.run();
        connect(group);
    }

    @Override public synchronized void stop() {
        if (!running) return;
        running = false;
        host = null;
        group.shutdownGracefully(0, 2, TimeUnit.SECONDS);
        log.accept("Closed.");
        changed.run();
    }

    private void connect(EventLoopGroup g) {
        Thread.ofVirtual().start(() -> {
            try {
                log.accept("Asking e4mc for the nearest relay...");
                var r = Net.HTTP.send(HttpRequest.newBuilder(URI.create(BROKER)).header("Accept", "application/json").timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() != 200) throw new java.io.IOException("e4mc answered with HTTP " + r.statusCode());
                JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
                open(g, o.get("host").getAsString(), o.get("port").getAsInt());
            } catch (Exception e) { lost(g, e.getMessage() == null ? e.toString() : e.getMessage()); }
        });
    }

    private void open(EventLoopGroup g, String relay, int port) throws Exception {
        QuicSslContext ssl = QuicSslContextBuilder.forClient().applicationProtocols("quiclime").build();
        ChannelHandler codec = new QuicClientCodecBuilder().sslEngineProvider(c -> ssl.newEngine(c.alloc(), relay, port))
                .initialMaxStreamsBidirectional(512).maxIdleTimeout(10, TimeUnit.SECONDS).initialMaxData(1L << 40)
                .initialMaxStreamDataBidirectionalRemote(1_250_000).initialMaxStreamDataBidirectionalLocal(1_250_000).build();
        Channel udp = new Bootstrap().group(g).channel(NioDatagramChannel.class).handler(codec).bind(0).sync().channel();
        try {
            QuicChannel quic = QuicChannel.newBootstrap(udp).handler(new ChannelInboundHandlerAdapter()).streamHandler(new ChannelInitializer<QuicStreamChannel>() {
                @Override protected void initChannel(QuicStreamChannel ch) { player(ch); }
            }).remoteAddress(new InetSocketAddress(relay, port)).connect().get(15, TimeUnit.SECONDS);
            quic.closeFuture().addListener(f -> { udp.close(); lost(g, "the relay closed the connection"); });
            QuicStreamChannel control = quic.createStream(QuicStreamType.BIDIRECTIONAL, new ControlReader()).get(10, TimeUnit.SECONDS);
            byte[] msg = "{\"kind\":\"request_domain_assignment\"}".getBytes(StandardCharsets.UTF_8); // under 128 bytes, so the length is one byte
            control.writeAndFlush(control.alloc().buffer().writeByte(msg.length).writeBytes(msg));
            g.schedule(() -> { if (running && g == group && host == null && quic.isActive()) { log.accept("No address received."); quic.close(); } }, 15, TimeUnit.SECONDS);
        } catch (Exception e) { udp.close(); throw e; }
    }

    /** The address changes with every new connection, so the panel is told each time. */
    private synchronized void lost(EventLoopGroup g, String why) {
        if (!running || g != group) return;
        host = null;
        int wait = Math.min(60, 3 << Math.min(failures++, 5));
        log.accept("Not connected: " + why + ". Trying again in " + wait + " seconds.");
        changed.run();
        g.schedule(() -> connect(g), wait, TimeUnit.SECONDS);
    }

    /** Messages are JSON with a varint length in front. */
    private final class ControlReader extends ByteToMessageDecoder {
        @Override protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
            in.markReaderIndex();
            int len = 0;
            for (int shift = 0; ; shift += 7) {
                if (!in.isReadable()) { in.resetReaderIndex(); return; }
                byte b = in.readByte();
                len |= (b & 0x7F) << shift;
                if (b >= 0) break;
                if (shift >= 14) { ctx.close(); return; }
            }
            if (in.readableBytes() < len) { in.resetReaderIndex(); return; }
            JsonObject o = JsonParser.parseString(in.readCharSequence(len, StandardCharsets.UTF_8).toString()).getAsJsonObject();
            switch (o.get("kind").getAsString()) {
                case "domain_assignment_complete" -> {
                    String d = o.get("domain").getAsString();
                    if (!running || !Tunnel.HOST.matcher(d).matches()) return;
                    host = d;
                    failures = 0;
                    log.accept("Address: " + d);
                    changed.run();
                }
                case "request_message_broadcast" -> log.accept("Message from e4mc: " + o.get("message").getAsString());
                default -> {}
            }
        }
        @Override public void exceptionCaught(ChannelHandlerContext ctx, Throwable e) { log.accept("e4mc sent something unexpected: " + e.getMessage()); ctx.channel().parent().close(); }
    }

    private void player(QuicStreamChannel remote) {
        remote.config().setAutoRead(false);
        // Netty needs both ends on one event loop to keep reads and writes in order
        ChannelFuture f = new Bootstrap().group(remote.eventLoop()).channel(NioSocketChannel.class).option(ChannelOption.AUTO_READ, false).option(ChannelOption.TCP_NODELAY, true)
                .handler(new Pipe(remote)).connect("127.0.0.1", Props.port());
        remote.pipeline().addLast(new Pipe(f.channel()));
        f.addListener(x -> { if (x.isSuccess()) { remote.read(); f.channel().read(); } else remote.close(); });
    }

    /** Copies one direction, reading more only once the other side has taken the last piece. */
    private static final class Pipe extends ChannelInboundHandlerAdapter {
        private final Channel to;
        Pipe(Channel to) { this.to = to; }
        @Override public void channelRead(ChannelHandlerContext ctx, Object msg) {
            to.writeAndFlush(msg).addListener(f -> { if (f.isSuccess()) ctx.channel().read(); else ctx.close(); });
        }
        @Override public void channelInactive(ChannelHandlerContext ctx) { to.close(); }
        @Override public void exceptionCaught(ChannelHandlerContext ctx, Throwable e) { ctx.close(); }
    }
}
