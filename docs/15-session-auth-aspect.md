# Session auth aspect

The assignment required aspect-oriented programming somewhere in the
project. This is where it went and why.

## The problem

Every endpoint except register and login needs a valid session. Before
the aspect, every controller method did the same dance: pull the
sessionId out of the request, call `authService.validateSession`,
throw a 401 if it's empty, look up the user id. Nineteen copies of that
block across the controllers. Nineteen places to forget it, and a few
of them had already drifted slightly different error messages.

## What it looks like now

Controllers annotate a method with `@RequiresSession` and that's it.
`SessionAuthAspect` (in the `aspect` package) intercepts the call:

1. Finds the session token. It checks method parameters named
   `sessionId` first, then looks for a `sessionId()` accessor on any
   request-body object, which covers the multipart upload too.
2. No token, or a token that doesn't validate: 401, the controller
   method never runs.
3. Valid token: the user id goes into `SessionContext`, a ThreadLocal,
   and the controller reads it with `SessionContext.userId()`.
4. The ThreadLocal is cleared in a finally block so nothing leaks
   between requests sharing a thread.

It's fail-closed: if the aspect can't find a token at all, the answer
is 401, not a free pass.

## Why authorization and not logging

AOP examples in textbooks are usually logging or timing, but those are
decorative — the app works fine without them, which makes the aspect
look like homework stapled on afterwards. Authorization is the case
where the cross-cutting part is real: it genuinely applies to most
endpoints, it genuinely has nothing to do with the business logic
inside them, and getting it wrong is a security hole. The before/after
diff deleted more code than it added, which is usually a good sign.

## Tests

`SessionAuthAspectTest` — 5 tests: missing token rejected, invalid
token rejected, valid token lets the method run, the user id is
visible inside the method through the context, and the context is
cleared afterwards.
